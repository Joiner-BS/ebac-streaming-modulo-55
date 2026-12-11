package br.com.ebac.streaming.dominio;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Testa as permissões etárias conforme as regras dos slides.
 * Não utiliza Spring ou banco de dados.
 */
class PerfilAcessoTest {

    /**
     * Verifica as classificações válidas e o efeito da autorização.
     * A autorização não amplia as permissões do perfil infantil.
     */
    @ParameterizedTest(
            name = "{0}, classificação {1}, autorização {2}: permitido = {3}"
    )
    @CsvSource({
            "INFANTIL, 0, false, true",
            "INFANTIL, 12, false, true",
            "INFANTIL, 16, false, false",
            "INFANTIL, 18, false, false",
            "INFANTIL, 16, true, false",
            "INFANTIL, 18, true, false",

            "ADOLESCENTE, 0, false, true",
            "ADOLESCENTE, 12, false, true",
            "ADOLESCENTE, 16, false, true",
            "ADOLESCENTE, 18, false, false",
            "ADOLESCENTE, 18, true, true",

            "ADULTO, 0, false, true",
            "ADULTO, 12, false, true",
            "ADULTO, 16, false, true",
            "ADULTO, 18, false, true"
    })
    void deveVerificarAcessoPorClassificacao(
            Perfil perfil,
            int classificacaoEtaria,
            boolean autorizadoConteudoAdulto,
            boolean esperado) {

        assertEquals(
                esperado,
                perfil.permiteClassificacao(
                        classificacaoEtaria,
                        autorizadoConteudoAdulto
                )
        );
    }

    /**
     * O projeto aceita apenas as classificações 0, 12, 16 e 18.
     * Nem mesmo o perfil adulto deve aceitar valores inválidos.
     */
    @ParameterizedTest(name = "Deve rejeitar classificação {0}")
    @ValueSource(ints = {-1, 10, 14, 20})
    void deveRejeitarClassificacaoInvalida(int classificacaoEtaria) {

        assertThrows(
                IllegalArgumentException.class,
                () -> Perfil.ADULTO.permiteClassificacao(
                        classificacaoEtaria,
                        false
                )
        );
    }
}