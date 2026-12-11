package br.com.ebac.streaming.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Testa as regras de plano sem Spring ou banco de dados.
 */
class PlanoTest {

    /**
     * O limite considera somente os usuários adicionais.
     * O assinante não entra nessa contagem.
     */
    @ParameterizedTest(name = "{0} deve permitir {1} vinculados")
    @CsvSource({
            "BASIC, 0",
            "STANDARD, 2",
            "PREMIUM, 4"
    })
    void deveInformarLimiteDeVinculados(
            Plano plano,
            int limiteEsperado) {

        assertEquals(limiteEsperado, plano.limiteVinculados());
    }

    /**
     * Verifica todas as combinações entre plano da conta
     * e plano mínimo exigido pelo filme.
     */
    @ParameterizedTest(
            name = "Conta {0}, filme {1}: acesso permitido = {2}"
    )
    @CsvSource({
            "BASIC, BASIC, true",
            "BASIC, STANDARD, false",
            "BASIC, PREMIUM, false",
            "STANDARD, BASIC, true",
            "STANDARD, STANDARD, true",
            "STANDARD, PREMIUM, false",
            "PREMIUM, BASIC, true",
            "PREMIUM, STANDARD, true",
            "PREMIUM, PREMIUM, true"
    })
    void deveVerificarAcessoPeloPlano(
            Plano planoDaConta,
            Plano planoMinimoDoFilme,
            boolean esperado) {

        assertEquals(
                esperado,
                planoDaConta.permiteAcesso(planoMinimoDoFilme)
        );
    }

    @Test
    @DisplayName("Deve rejeitar plano mínimo ausente")
    void deveRejeitarPlanoMinimoAusente() {

        assertThrows(
                IllegalArgumentException.class,
                () -> Plano.PREMIUM.permiteAcesso(null)
        );
    }
}