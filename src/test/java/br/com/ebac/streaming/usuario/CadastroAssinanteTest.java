package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.conta.Conta;
import br.com.ebac.streaming.conta.ContaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testa o cadastro sem Spring e sem banco.
 * A geração do hash é simulada para isolar a regra de cadastro.
 */
@ExtendWith(MockitoExtension.class)
class CadastroAssinanteTest {

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private CadastroUsuarioService service;

    @ParameterizedTest
    @EnumSource(Plano.class)
    void deveCadastrarAssinanteAdultoComPlanoEscolhido(Plano plano) {

        CadastroAssinanteRequest dados = new CadastroAssinanteRequest(
                "Ana",
                "ANA@example.com",
                18,
                "Senha55!Teste",
                plano
        );

        when(usuarioRepository.existsByEmail("ana@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("Senha55!Teste"))
                .thenReturn("hash-simulado");

        // Os mocks devolvem as entidades recebidas para salvar.
        when(contaRepository.save(any(Conta.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        when(usuarioRepository.save(any(Usuario.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        Usuario resultado = service.cadastrarAssinante(dados);

        assertEquals("Ana", resultado.getNome());
        assertEquals("ana@example.com", resultado.getEmail());
        assertEquals(18, resultado.getIdade());
        assertEquals(TipoUsuario.ASSINANTE, resultado.getTipo());
        assertEquals(Perfil.ADULTO, resultado.getPerfil());
        assertFalse(resultado.isAutorizadoConteudoAdulto());
        assertEquals("hash-simulado", resultado.getSenhaHash());
        assertNotNull(resultado.getConta());
        assertEquals(plano, resultado.getConta().getPlano());

        verify(usuarioRepository).existsByEmail("ana@example.com");
        verify(passwordEncoder).encode("Senha55!Teste");
        verify(contaRepository).save(resultado.getConta());
        verify(usuarioRepository).save(resultado);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 12, 17})
    void deveRejeitarAssinanteMenorDe18(int idade) {

        CadastroAssinanteRequest dados = new CadastroAssinanteRequest(
                "Ana", "ana@example.com", idade,
                "Senha55!Teste", Plano.BASIC
        );

        assertRejeitadoAntesDePersistir(dados);
    }

    @Test
    void deveRejeitarIdadeAusente() {

        CadastroAssinanteRequest dados = new CadastroAssinanteRequest(
                "Ana", "ana@example.com", null,
                "Senha55!Teste", Plano.BASIC
        );

        assertRejeitadoAntesDePersistir(dados);
    }

    @Test
    void deveRejeitarPlanoAusente() {

        CadastroAssinanteRequest dados = new CadastroAssinanteRequest(
                "Ana", "ana@example.com", 30,
                "Senha55!Teste", null
        );

        assertRejeitadoAntesDePersistir(dados);
    }

    @Test
    void deveRejeitarSenhaAcimaDe72Bytes() {

        CadastroAssinanteRequest dados = new CadastroAssinanteRequest(
                "Ana", "ana@example.com", 30,
                "😀".repeat(19), Plano.BASIC
        );

        assertRejeitadoAntesDePersistir(dados);
    }

    @Test
    void deveRejeitarEmailJaCadastrado() {

        CadastroAssinanteRequest dados = new CadastroAssinanteRequest(
                "Ana", "ANA@example.com", 30,
                "Senha55!Teste", Plano.STANDARD
        );

        when(usuarioRepository.existsByEmail("ana@example.com"))
                .thenReturn(true);

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrarAssinante(dados)
        );

        assertEquals(HttpStatus.CONFLICT, excecao.getStatusCode());

        verify(usuarioRepository).existsByEmail("ana@example.com");
        verify(usuarioRepository, never()).save(any(Usuario.class));
        verifyNoInteractions(contaRepository, passwordEncoder);
    }

    /**
     * Confere que dados incompatíveis com as regras de cadastro
     * são rejeitados antes de consultar ou gravar no banco.
     */
    private void assertRejeitadoAntesDePersistir(
            CadastroAssinanteRequest dados) {

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrarAssinante(dados)
        );

        assertEquals(HttpStatus.BAD_REQUEST, excecao.getStatusCode());

        verifyNoInteractions(
                contaRepository,
                usuarioRepository,
                passwordEncoder
        );
    }
}