package br.com.ebac.streaming.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifica a combinação das duas restrições de acesso.
 * Não utiliza Spring ou banco de dados.
 */
class PoliticaAcessoTest {

    private final PoliticaAcesso politica = new PoliticaAcesso();

    /**
     * O acesso só pode ser concedido quando plano e perfil permitem.
     * Ser adulto não dispensa o plano exigido.
     * Ter PREMIUM não dispensa a restrição etária.
     */
    @ParameterizedTest(
            name = "Conta {0}, perfil {1}, autorização {2}, filme {3}/{4}: {5}"
    )
    @CsvSource({
            "BASIC, ADULTO, false, PREMIUM, 18, false",
            "PREMIUM, INFANTIL, false, BASIC, 18, false",
            "PREMIUM, ADOLESCENTE, false, PREMIUM, 18, false",
            "PREMIUM, ADOLESCENTE, true, PREMIUM, 18, true",
            "STANDARD, ADOLESCENTE, false, STANDARD, 16, true",
            "STANDARD, INFANTIL, false, BASIC, 12, true",
            "BASIC, INFANTIL, true, BASIC, 16, false",
            "PREMIUM, ADULTO, false, PREMIUM, 18, true"
    })
    void deveCombinarPlanoEPerfil(
            Plano planoConta,
            Perfil perfil,
            boolean autorizadoConteudoAdulto,
            Plano planoMinimoFilme,
            int classificacaoEtaria,
            boolean esperado) {

        assertEquals(
                esperado,
                politica.podeAssistir(
                        planoConta,
                        perfil,
                        autorizadoConteudoAdulto,
                        planoMinimoFilme,
                        classificacaoEtaria
                )
        );
    }

    @Test
    void deveRejeitarPlanoDaContaAusente() {

        assertThrows(
                IllegalArgumentException.class,
                () -> politica.podeAssistir(
                        null,
                        Perfil.ADULTO,
                        false,
                        Plano.BASIC,
                        0
                )
        );
    }

    @Test
    void deveRejeitarPerfilAusente() {

        assertThrows(
                IllegalArgumentException.class,
                () -> politica.podeAssistir(
                        Plano.PREMIUM,
                        null,
                        false,
                        Plano.BASIC,
                        0
                )
        );
    }
}