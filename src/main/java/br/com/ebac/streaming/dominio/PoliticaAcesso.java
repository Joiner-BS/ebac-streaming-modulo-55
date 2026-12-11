package br.com.ebac.streaming.dominio;

import org.springframework.stereotype.Component;

/**
 * Centraliza a decisão de acesso a um filme.
 * Será utilizada tanto na listagem quanto na reprodução.
 */
@Component
public class PoliticaAcesso {

    /**
     * Permite assistir somente quando plano e perfil autorizam.
     *
     * @throws IllegalArgumentException quando os dados necessários
     *                                  estiverem ausentes ou inválidos
     */
    public boolean podeAssistir(
            Plano planoConta,
            Perfil perfil,
            boolean autorizadoConteudoAdulto,
            Plano planoMinimoFilme,
            int classificacaoEtaria) {

        if (planoConta == null) {
            throw new IllegalArgumentException(
                    "O plano da conta é obrigatório."
            );
        }

        if (perfil == null) {
            throw new IllegalArgumentException(
                    "O perfil do usuário é obrigatório."
            );
        }

        // Reutiliza a regra de plano, incluindo a validação
        // do plano mínimo exigido pelo filme.
        boolean permitidoPeloPlano =
                planoConta.permiteAcesso(planoMinimoFilme);

        // Reutiliza a regra etária, incluindo a validação
        // da classificação do filme.
        boolean permitidoPeloPerfil =
                perfil.permiteClassificacao(
                        classificacaoEtaria,
                        autorizadoConteudoAdulto
                );

        // As duas condições precisam ser verdadeiras.
        return permitidoPeloPlano && permitidoPeloPerfil;
    }
}