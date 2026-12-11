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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica migrações e encerramento com PostgreSQL real.
 * A classe não possui transação de teste.
 */
@SpringBootTest
@ActiveProfiles("test")
class MigracaoEncerramentoIntegrationTest {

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

    private Filme filme;

    @BeforeEach
    void prepararBanco() {

        limparDados();

        filme = filmeRepository.saveAndFlush(
                new Filme(
                        "Filme de teste",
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

    @ParameterizedTest(name = "{0} para {1}: excluir vinculados = {2}")
    @CsvSource({
            "BASIC, STANDARD, false",
            "BASIC, PREMIUM, false",
            "STANDARD, PREMIUM, false",
            "PREMIUM, STANDARD, true",
            "PREMIUM, BASIC, true",
            "STANDARD, BASIC, true",
            "BASIC, BASIC, false",
            "STANDARD, STANDARD, false",
            "PREMIUM, PREMIUM, false"
    })
    void devePersistirMigracaoEAplicarRegraDosVinculados(
            Plano origem,
            Plano destino,
            boolean excluirVinculados) {

        Usuario assinante = criarAssinante(
                "ana@example.com",
                origem
        );

        Long contaId = assinante.getConta().getId();

        // Preenche todas as vagas do plano de origem.
        List<Usuario> vinculados = criarVinculados(
                assinante.getId(),
                origem.limiteVinculados()
        );

        registrarVisualizacao(assinante);

        List<Long> historicosDosVinculados = new ArrayList<>();

        for (Usuario vinculado : vinculados) {
            historicosDosVinculados.add(
                    registrarVisualizacao(vinculado).getId()
            );
        }

        gerenciamentoService.migrarPlano(
                assinante.getId(),
                destino
        );

        // Consulta novamente para verificar a alteração confirmada.
        Conta contaSalva = contaRepository.findById(contaId)
                .orElseThrow();

        assertEquals(destino, contaSalva.getPlano());
        assertEquals(1L, contaRepository.count());
        assertEquals(1L, filmeRepository.count());
        assertTrue(usuarioRepository.existsById(assinante.getId()));

        for (Usuario vinculado : vinculados) {
            assertEquals(
                    !excluirVinculados,
                    usuarioRepository.existsById(vinculado.getId())
            );
        }

        for (Long historicoId : historicosDosVinculados) {
            assertEquals(
                    !excluirVinculados,
                    historicoRepository.existsById(historicoId)
            );
        }

        long quantidadeEsperada =
                excluirVinculados ? 0L : vinculados.size();

        assertEquals(
                quantidadeEsperada,
                usuarioRepository.countByContaIdAndTipo(
                        contaId,
                        TipoUsuario.NAO_ASSINANTE
                )
        );

        // O assinante e seu histórico devem permanecer.
        assertEquals(1L + quantidadeEsperada, usuarioRepository.count());
        assertEquals(1L + quantidadeEsperada, historicoRepository.count());

        /*
         * No downgrade PREMIUM → STANDARD, todos os antigos
         * vinculados foram excluídos. Agora podem ser criados
         * dois novos, conforme os slides.
         */
        if (excluirVinculados && destino == Plano.STANDARD) {

            cadastroService.cadastrarVinculado(
                    assinante.getId(),
                    dados("novo1@example.com")
            );

            cadastroService.cadastrarVinculado(
                    assinante.getId(),
                    dados("novo2@example.com")
            );

            ResponseStatusException excecao = assertThrows(
                    ResponseStatusException.class,
                    () -> cadastroService.cadastrarVinculado(
                            assinante.getId(),
                            dados("novo3@example.com")
                    )
            );

            assertEquals(HttpStatus.CONFLICT, excecao.getStatusCode());

            assertEquals(
                    2L,
                    usuarioRepository.countByContaIdAndTipo(
                            contaId,
                            TipoUsuario.NAO_ASSINANTE
                    )
            );
        }
    }

    @Test
    void deveEncerrarSomenteAPropriaContaPreservandoCatalogo() {

        Usuario assinante = criarAssinante(
                "ana@example.com",
                Plano.PREMIUM
        );

        Long contaEncerradaId = assinante.getConta().getId();

        List<Usuario> vinculados = criarVinculados(
                assinante.getId(),
                2
        );

        registrarVisualizacao(assinante);

        for (Usuario vinculado : vinculados) {
            registrarVisualizacao(vinculado);
        }

        // Uma segunda conta não pode ser afetada pelo encerramento.
        Usuario outroAssinante = criarAssinante(
                "carlos@example.com",
                Plano.BASIC
        );

        Long outraContaId = outroAssinante.getConta().getId();

        HistoricoVisualizacao historicoPreservado =
                registrarVisualizacao(outroAssinante);

        gerenciamentoService.encerrarConta(assinante.getId());

        assertFalse(contaRepository.existsById(contaEncerradaId));
        assertFalse(usuarioRepository.existsById(assinante.getId()));

        for (Usuario vinculado : vinculados) {
            assertFalse(usuarioRepository.existsById(vinculado.getId()));
        }

        assertTrue(contaRepository.existsById(outraContaId));
        assertTrue(usuarioRepository.existsById(outroAssinante.getId()));
        assertTrue(historicoRepository.existsById(
                historicoPreservado.getId()
        ));

        assertEquals(1L, contaRepository.count());
        assertEquals(1L, usuarioRepository.count());
        assertEquals(1L, historicoRepository.count());

        // O filme e seus gêneros permanecem no catálogo.
        assertTrue(filmeRepository.existsById(filme.getId()));
        assertEquals(1L, filmeRepository.count());
    }

    private Usuario criarAssinante(String email, Plano plano) {

        return cadastroService.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Assinante",
                        email,
                        30,
                        "Senha55!Teste",
                        plano
                )
        );
    }

    private List<Usuario> criarVinculados(
            Long assinanteId,
            int quantidade) {

        List<Usuario> usuarios = new ArrayList<>();

        for (int i = 0; i < quantidade; i++) {
            usuarios.add(
                    cadastroService.cadastrarVinculado(
                            assinanteId,
                            dados("vinculado" + i + "@example.com")
                    )
            );
        }

        return usuarios;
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

    /**
     * Prepara registros diretamente para testar sua preservação
     * ou exclusão. Não simula a reprodução de um filme.
     */
    private HistoricoVisualizacao registrarVisualizacao(
            Usuario usuario) {

        return historicoRepository.saveAndFlush(
                new HistoricoVisualizacao(
                        usuario,
                        filme,
                        Instant.parse("2026-01-01T10:00:00Z")
                )
        );
    }

    private void limparDados() {
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
        filmeRepository.deleteAll();
    }
}