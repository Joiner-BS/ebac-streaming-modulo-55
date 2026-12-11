package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.conta.ContaRepository;
import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica a disputa pela última vaga com PostgreSQL real.
 * Cada chamada ao serviço utiliza sua própria transação.
 */
@SpringBootTest
@ActiveProfiles("test")
class ConcorrenciaCadastroVinculadoTest {

    @Autowired
    private CadastroUsuarioService service;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private HistoricoVisualizacaoRepository historicoRepository;

    private Long assinanteId;
    private Long contaId;

    @BeforeEach
    void prepararBanco() {

        limparDados();

        Usuario assinante = service.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Ana",
                        "ana@example.com",
                        30,
                        "Senha55!Teste",
                        Plano.STANDARD
                )
        );

        assinanteId = assinante.getId();
        contaId = assinante.getConta().getId();

        // Ocupa uma das duas vagas do STANDARD.
        service.cadastrarVinculado(
                assinanteId,
                dados("existente@example.com")
        );
    }

    @AfterEach
    void limparBanco() {
        limparDados();
    }

    @Test
    void devePermitirSomenteUmCadastroNaUltimaVaga() throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        // Aguarda as duas tarefas ficarem prontas.
        CountDownLatch prontas = new CountDownLatch(2);

        // Libera as duas tarefas a partir do mesmo ponto.
        CountDownLatch iniciar = new CountDownLatch(1);

        try {
            Future<Boolean> primeira = executor.submit(
                    () -> tentarCadastrar(
                            "primeira@example.com",
                            prontas,
                            iniciar
                    )
            );

            Future<Boolean> segunda = executor.submit(
                    () -> tentarCadastrar(
                            "segunda@example.com",
                            prontas,
                            iniciar
                    )
            );

            assertTrue(
                    prontas.await(10, TimeUnit.SECONDS),
                    "As duas tarefas devem ficar prontas."
            );

            iniciar.countDown();

            // Os limites evitam uma espera indefinida do teste.
            boolean primeiraCriada =
                    primeira.get(30, TimeUnit.SECONDS);

            boolean segundaCriada =
                    segunda.get(30, TimeUnit.SECONDS);

            // Exatamente uma deve ser criada e a outra rejeitada.
            assertNotEquals(primeiraCriada, segundaCriada);

            assertEquals(
                    2L,
                    usuarioRepository.countByContaIdAndTipo(
                            contaId,
                            TipoUsuario.NAO_ASSINANTE
                    )
            );

            // Um assinante e dois vinculados.
            assertEquals(3L, usuarioRepository.count());
            assertEquals(1L, contaRepository.count());

            // Confere também quais cadastros chegaram ao banco.
            assertEquals(
                    primeiraCriada,
                    usuarioRepository.existsByEmail(
                            "primeira@example.com"
                    )
            );

            assertEquals(
                    segundaCriada,
                    usuarioRepository.existsByEmail(
                            "segunda@example.com"
                    )
            );

        } finally {
            // Libera eventuais tarefas ainda aguardando o sinal.
            iniciar.countDown();

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS),
                    "As tarefas devem terminar antes da limpeza do banco."
            );
        }
    }

    /**
     * Retorna true para cadastro concluído e false para cota atingida.
     * Qualquer outro erro é propagado, fazendo o teste reprovar.
     */
    private boolean tentarCadastrar(
            String email,
            CountDownLatch prontas,
            CountDownLatch iniciar) throws InterruptedException {

        prontas.countDown();

        if (!iniciar.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException(
                    "O início das tarefas não foi autorizado a tempo."
            );
        }

        try {
            service.cadastrarVinculado(assinanteId, dados(email));
            return true;

        } catch (ResponseStatusException excecao) {

            if (HttpStatus.CONFLICT.equals(excecao.getStatusCode())) {
                return false;
            }

            throw excecao;
        }
    }

    private CadastroVinculadoRequest dados(String email) {

        return new CadastroVinculadoRequest(
                "Vinculado",
                email,
                20,
                "Senha55!Teste",
                false
        );
    }

    private void limparDados() {
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
    }
}