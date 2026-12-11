package br.com.ebac.streaming.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Testa a classificação etária sem Spring ou banco de dados.
 */
class PerfilTest {

    /**
     * Exercita os limites entre os três perfis.
     * Cada linha representa uma execução independente.
     */
    @ParameterizedTest(name = "Idade {0} deve resultar em {1}")
    @CsvSource({
            "0, INFANTIL",
            "11, INFANTIL",
            "12, ADOLESCENTE",
            "17, ADOLESCENTE",
            "18, ADULTO",
            "80, ADULTO"
    })
    void deveClassificarPerfilPelaIdade(
            int idade,
            Perfil esperado) {

        Perfil resultado = Perfil.porIdade(idade);

        assertEquals(esperado, resultado);
    }

    @Test
    @DisplayName("Deve rejeitar idade negativa")
    void deveRejeitarIdadeNegativa() {

        assertThrows(
                IllegalArgumentException.class,
                () -> Perfil.porIdade(-1)
        );
    }
}