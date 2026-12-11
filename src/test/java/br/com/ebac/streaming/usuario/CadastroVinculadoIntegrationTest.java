package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.conta.ContaRepository;
import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica o cadastro de vinculados com PostgreSQL real.
 * As transações são controladas pelo serviço.
 */
@SpringBootTest
@ActiveProfiles("test")
class CadastroVinculadoIntegrationTest {

    @Autowired
    private CadastroUsuarioService service;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private HistoricoVisualizacaoRepository historicoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long assinanteId;
    private Long contaId;

    @BeforeEach
    void prepararBanco() {

        limparDados();

        // Cada teste começa com uma conta STANDARD e seu assinante.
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
    }

    @AfterEach
    void limparBanco() {
        limparDados();
    }

    @Test
    void devePersistirVinculadoNaContaDoAssinante() {

        service.cadastrarVinculado(
                assinanteId,
                dados("BRUNO@example.com")
        );

        Usuario salvo = usuarioRepository
                .findByEmail("bruno@example.com")
                .orElseThrow();

        assertNotNull(salvo.getId());
        assertEquals("Bruno", salvo.getNome());
        assertEquals(15, salvo.getIdade());
        assertEquals(TipoUsuario.NAO_ASSINANTE, salvo.getTipo());
        assertEquals(Perfil.ADOLESCENTE, salvo.getPerfil());
        assertTrue(salvo.isAutorizadoConteudoAdulto());

        // Confere a chave estrangeira da conta.
        assertEquals(contaId, salvo.getConta().getId());

        assertNotEquals("Senha55!Teste", salvo.getSenhaHash());
        assertTrue(passwordEncoder.matches(
                "Senha55!Teste",
                salvo.getSenhaHash()
        ));

        // Nenhuma nova conta deve ser criada para o vinculado.
        assertEquals(1L, contaRepository.count());
        assertEquals(2L, usuarioRepository.count());
    }

    @Test
    void deveBloquearTerceiroVinculadoNoStandard() {

        service.cadastrarVinculado(
                assinanteId,
                dados("primeiro@example.com")
        );

        service.cadastrarVinculado(
                assinanteId,
                dados("segundo@example.com")
        );

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrarVinculado(
                        assinanteId,
                        dados("terceiro@example.com")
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

        assertFalse(usuarioRepository.existsByEmail(
                "terceiro@example.com"
        ));

        // Um assinante e dois vinculados.
        assertEquals(3L, usuarioRepository.count());
    }

    @Test
    void deveImpedirQueVinculadoAdicioneOutroUsuario() {

        Usuario vinculado = service.cadastrarVinculado(
                assinanteId,
                dados("bruno@example.com")
        );

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrarVinculado(
                        vinculado.getId(),
                        dados("outro@example.com")
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, excecao.getStatusCode());
        assertFalse(usuarioRepository.existsByEmail(
                "outro@example.com"
        ));

        assertEquals(
                1L,
                usuarioRepository.countByContaIdAndTipo(
                        contaId,
                        TipoUsuario.NAO_ASSINANTE
                )
        );
    }

    private CadastroVinculadoRequest dados(String email) {

        return new CadastroVinculadoRequest(
                "Bruno",
                email,
                15,
                "Senha55!Teste",
                true
        );
    }

    private void limparDados() {
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
    }
}