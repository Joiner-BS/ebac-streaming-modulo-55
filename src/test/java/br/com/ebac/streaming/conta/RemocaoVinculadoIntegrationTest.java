package br.com.ebac.streaming.conta;

import br.com.ebac.streaming.dominio.Plano;

import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.filme.Filme;
import br.com.ebac.streaming.filme.FilmeRepository;
import br.com.ebac.streaming.historico.HistoricoVisualizacao;
import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import br.com.ebac.streaming.usuario.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica exclusão e preservação de dados com PostgreSQL real.
 * As transações são controladas pelos serviços.
 */
@SpringBootTest
@ActiveProfiles("test")
class RemocaoVinculadoIntegrationTest {

    @Autowired
    private CadastroUsuarioService cadastroService;

    @Autowired
    private GerenciamentoContaService gerenciamentoService;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private FilmeRepository filmeRepository;

    @Autowired
    private HistoricoVisualizacaoRepository historicoRepository;

    private Usuario assinante;
    private Usuario primeiroVinculado;
    private Usuario segundoVinculado;
    private Filme filme;

    @BeforeEach
    void prepararBanco() {

        limparDados();

        assinante = cadastroService.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Ana", "ana@example.com", 30,
                        "Senha55!Teste", Plano.STANDARD
                )
        );

        primeiroVinculado = cadastroService.cadastrarVinculado(
                assinante.getId(),
                dados("primeiro@example.com")
        );

        segundoVinculado = cadastroService.cadastrarVinculado(
                assinante.getId(),
                dados("segundo@example.com")
        );

        filme = filmeRepository.saveAndFlush(
                new Filme(
                        "Aventura de teste",
                        0,
                        Set.of("Aventura"),
                        Plano.BASIC,
                        0
                )
        );
    }

    @AfterEach
    void limparBanco() {
        limparDados();
    }

    @Test
    void deveExcluirSomenteVinculadoESeuHistorico() {

        // Duas visualizações do usuário que será removido.
        registrarVisualizacao(
                primeiroVinculado,
                "2026-01-01T10:00:00Z"
        );
        registrarVisualizacao(
                primeiroVinculado,
                "2026-01-01T11:00:00Z"
        );

        // Visualização de outro usuário, que deve permanecer.
        HistoricoVisualizacao historicoPreservado =
                registrarVisualizacao(
                        segundoVinculado,
                        "2026-01-01T12:00:00Z"
                );

        assertEquals(3L, historicoRepository.count());

        gerenciamentoService.removerVinculado(
                assinante.getId(),
                primeiroVinculado.getId()
        );

        assertFalse(usuarioRepository.existsById(
                primeiroVinculado.getId()
        ));
        assertTrue(usuarioRepository.existsById(
                segundoVinculado.getId()
        ));
        assertTrue(usuarioRepository.existsById(
                assinante.getId()
        ));

        assertEquals(2L, usuarioRepository.count());
        assertEquals(1L, contaRepository.count());
        assertEquals(1L, filmeRepository.count());

        // Confere que restou exatamente o histórico do outro usuário.
        assertEquals(1L, historicoRepository.count());
        assertTrue(historicoRepository.existsById(
                historicoPreservado.getId()
        ));
    }

    @Test
    void deveLiberarVagaParaNovoVinculado() {

        Long contaId = assinante.getConta().getId();

        gerenciamentoService.removerVinculado(
                assinante.getId(),
                primeiroVinculado.getId()
        );

        Usuario novo = cadastroService.cadastrarVinculado(
                assinante.getId(),
                dados("novo@example.com")
        );

        assertNotNull(novo.getId());
        assertTrue(usuarioRepository.existsByEmail(
                "novo@example.com"
        ));
        assertFalse(usuarioRepository.existsById(
                primeiroVinculado.getId()
        ));

        assertEquals(
                2L,
                usuarioRepository.countByContaIdAndTipo(
                        contaId,
                        TipoUsuario.NAO_ASSINANTE
                )
        );
        assertEquals(1L, contaRepository.count());
    }

    @Test
    void devePreservarUsuarioEHistoricoDeOutraConta() {

        Usuario outroAssinante = cadastroService.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Carlos", "carlos@example.com", 40,
                        "Senha55!Teste", Plano.STANDARD
                )
        );

        Usuario outroVinculado = cadastroService.cadastrarVinculado(
                outroAssinante.getId(),
                dados("outra-conta@example.com")
        );

        HistoricoVisualizacao historico =
                registrarVisualizacao(
                        outroVinculado,
                        "2026-01-01T13:00:00Z"
                );

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                () -> gerenciamentoService.removerVinculado(
                        assinante.getId(),
                        outroVinculado.getId()
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, excecao.getStatusCode());

        assertTrue(usuarioRepository.existsById(
                outroVinculado.getId()
        ));
        assertTrue(historicoRepository.existsById(
                historico.getId()
        ));

        assertEquals(5L, usuarioRepository.count());
        assertEquals(2L, contaRepository.count());
        assertEquals(1L, historicoRepository.count());
        assertEquals(1L, filmeRepository.count());
    }

    /**
     * Prepara histórico diretamente no repositório.
     * A reprodução via API será implementada posteriormente.
     */
    private HistoricoVisualizacao registrarVisualizacao(
            Usuario usuario,
            String instante) {

        return historicoRepository.saveAndFlush(
                new HistoricoVisualizacao(
                        usuario,
                        filme,
                        Instant.parse(instante)
                )
        );
    }

    private CadastroVinculadoRequest dados(String email) {

        return new CadastroVinculadoRequest(
                "Vinculado", email, 20,
                "Senha55!Teste", false
        );
    }

    private void limparDados() {
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
        filmeRepository.deleteAll();
    }
}