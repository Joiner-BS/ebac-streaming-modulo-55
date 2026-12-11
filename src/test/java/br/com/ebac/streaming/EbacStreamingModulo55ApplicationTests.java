package br.com.ebac.streaming;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Confere a inicialização do contexto Spring
 * com o banco PostgreSQL exclusivo dos testes.
 */
@SpringBootTest
@ActiveProfiles("test")
class EbacStreamingModulo55ApplicationTests {

    @Test
    void contextLoads() {
        // A falha de inicialização do contexto reprova este teste.
    }
}