package br.com.ebac.streaming.conta;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.TipoUsuario;
import br.com.ebac.streaming.dominio.Perfil;


import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import br.com.ebac.streaming.usuario.Usuario;
import br.com.ebac.streaming.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Testa migração e encerramento sem Spring ou banco.
 */
@ExtendWith(MockitoExtension.class)
class MigracaoEncerramentoTest {

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private HistoricoVisualizacaoRepository historicoRepository;

    @InjectMocks
    private GerenciamentoContaService service;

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
    void deveAplicarRegraDaMigracao(
            Plano origem,
            Plano destino,
            boolean excluirVinculados) {

        Usuario assinante = prepararAssinante(origem);
        Conta conta = assinante.getConta();

        Usuario vinculado = usuario(
                2L,
                TipoUsuario.NAO_ASSINANTE,
                conta
        );

        // Somente downgrades precisam consultar os vinculados.
        if (excluirVinculados) {
            when(usuarioRepository.findByContaIdAndTipoOrderByIdAsc(
                    10L, TipoUsuario.NAO_ASSINANTE
            )).thenReturn(List.of(vinculado));
        }

        Conta resultado = service.migrarPlano(1L, destino);

        assertSame(conta, resultado);
        assertEquals(destino, resultado.getPlano());

        if (excluirVinculados) {
            var ordem = inOrder(
                    historicoRepository,
                    usuarioRepository
            );

            ordem.verify(historicoRepository).deleteByUsuarioId(2L);
            ordem.verify(usuarioRepository).delete(vinculado);

        } else {
            verifyNoInteractions(historicoRepository);

            verify(usuarioRepository, never())
                    .delete(any(Usuario.class));

            verify(usuarioRepository, never())
                    .findByContaIdAndTipoOrderByIdAsc(
                            10L,
                            TipoUsuario.NAO_ASSINANTE
                    );
        }

        // Migração nunca exclui o assinante ou a conta.
        verify(usuarioRepository, never()).delete(assinante);
        verify(contaRepository, never()).delete(any(Conta.class));
        verify(contaRepository).buscarPorIdComBloqueio(10L);
    }

    @Test
    void deveEncerrarContaExcluindoHistoricosEUsuarios() {

        Usuario assinante = prepararAssinante(Plano.PREMIUM);
        Conta conta = assinante.getConta();

        Usuario vinculado = usuario(
                2L,
                TipoUsuario.NAO_ASSINANTE,
                conta
        );

        when(usuarioRepository.findByContaIdAndTipoOrderByIdAsc(
                10L, TipoUsuario.NAO_ASSINANTE
        )).thenReturn(List.of(vinculado));

        service.encerrarConta(1L);

        // As referências são removidas antes dos registros referenciados.
        var ordem = inOrder(
                historicoRepository,
                usuarioRepository,
                contaRepository
        );

        ordem.verify(historicoRepository).deleteByUsuarioId(2L);
        ordem.verify(usuarioRepository).delete(vinculado);
        ordem.verify(historicoRepository).deleteByUsuarioId(1L);
        ordem.verify(usuarioRepository).delete(assinante);
        ordem.verify(contaRepository).delete(conta);
    }

    @Test
    void deveBloquearNaoAssinanteNasDuasOperacoes() {

        Conta conta = new Conta(Plano.STANDARD);

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.of(
                        usuario(1L, TipoUsuario.NAO_ASSINANTE, conta)
                ));

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> service.migrarPlano(1L, Plano.PREMIUM)
        );

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> service.encerrarConta(1L)
        );

        verifyNoInteractions(contaRepository, historicoRepository);
        verify(usuarioRepository, never()).delete(any(Usuario.class));
    }

    @Test
    void deveRejeitarSolicitanteInexistenteNasDuasOperacoes() {

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> service.migrarPlano(1L, Plano.PREMIUM)
        );

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> service.encerrarConta(1L)
        );

        verifyNoInteractions(contaRepository, historicoRepository);
    }

    @Test
    void deveRejeitarNovoPlanoAusente() {

        assertStatus(
                HttpStatus.BAD_REQUEST,
                () -> service.migrarPlano(1L, null)
        );

        verifyNoInteractions(
                contaRepository,
                usuarioRepository,
                historicoRepository
        );
    }

    private Usuario prepararAssinante(Plano plano) {

        Conta conta = new Conta(plano);
        ReflectionTestUtils.setField(conta, "id", 10L);

        Usuario assinante = usuario(
                1L, TipoUsuario.ASSINANTE, conta
        );

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.of(assinante));

        when(contaRepository.buscarPorIdComBloqueio(10L))
                .thenReturn(Optional.of(conta));

        return assinante;
    }

    private Usuario usuario(
            Long id,
            TipoUsuario tipo,
            Conta conta) {

        Usuario usuario = new Usuario(
                "Usuario", "usuario@example.com", 30,
                "hash", tipo, Perfil.ADULTO, false, conta
        );

        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    private void assertStatus(
            HttpStatus esperado,
            org.junit.jupiter.api.function.Executable operacao) {

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                operacao
        );

        assertEquals(esperado, excecao.getStatusCode());
    }
}