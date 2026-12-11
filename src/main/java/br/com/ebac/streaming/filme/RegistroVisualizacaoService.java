package br.com.ebac.streaming.filme;

import br.com.ebac.streaming.historico.HistoricoVisualizacao;
import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.PoliticaAcesso;
import br.com.ebac.streaming.conta.Conta;
import br.com.ebac.streaming.conta.ContaRepository;
import br.com.ebac.streaming.usuario.Usuario;
import br.com.ebac.streaming.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class RegistroVisualizacaoService {

    private final UsuarioRepository usuarioRepository;
    private final ContaRepository contaRepository;
    private final FilmeRepository filmeRepository;
    private final HistoricoVisualizacaoRepository historicoRepository;
    private final PoliticaAcesso politicaAcesso;

    public RegistroVisualizacaoService(
            UsuarioRepository usuarioRepository,
            ContaRepository contaRepository,
            FilmeRepository filmeRepository,
            HistoricoVisualizacaoRepository historicoRepository,
            PoliticaAcesso politicaAcesso
    ) {
        this.usuarioRepository = usuarioRepository;
        this.contaRepository = contaRepository;
        this.filmeRepository = filmeRepository;
        this.historicoRepository = historicoRepository;
        this.politicaAcesso = politicaAcesso;
    }

    @Transactional(readOnly = true)
    public int validarEObterDuracao(Long usuarioId, Long filmeId) {
        Usuario usuario = buscarUsuario(usuarioId);
        Filme filme = buscarFilme(filmeId);

        validarAcesso(
                usuario,
                usuario.getConta().getPlano(),
                filme
        );

        validarDuracao(filme.getDuracaoSegundos());

        return filme.getDuracaoSegundos();
    }

    @Transactional
    public AssistirFilmeResponse registrar(
            Long usuarioId,
            Long filmeId,
            int duracaoSimulada
    ) {
        // Primeiro consulta apenas o identificador da conta.
        Long contaId = usuarioRepository.buscarContaIdPorUsuarioId(usuarioId)
                .orElseThrow(this::sessaoInvalida);

        // Utiliza o mesmo bloqueio das operações de gerenciamento.
        Conta conta = contaRepository.buscarPorIdComBloqueio(contaId)
                .orElseThrow(this::sessaoInvalida);

        // Carrega o usuário depois de adquirir o bloqueio.
        // Ele pode ter sido excluído enquanto aguardávamos.
        Usuario usuario = buscarUsuario(usuarioId);
        Filme filme = buscarFilme(filmeId);

        // Confere as permissões atuais, inclusive após uma migração de plano.
        validarAcesso(usuario, conta.getPlano(), filme);

        // Salva um novo registro para cada visualização concluída.
        historicoRepository.save(
                new HistoricoVisualizacao(
                        usuario,
                        filme,
                        Instant.now()
                )
        );

        return new AssistirFilmeResponse(
                "Filme assistido.",
                filme.getId(),
                filme.getTitulo(),
                duracaoSimulada
        );
    }

    private Usuario buscarUsuario(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(this::sessaoInvalida);
    }

    private Filme buscarFilme(Long filmeId) {
        return filmeRepository.findById(filmeId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Filme não encontrado."
                        )
                );
    }

    private void validarAcesso(
            Usuario usuario,
            Plano planoConta,
            Filme filme
    ) {
        boolean permitido = politicaAcesso.podeAssistir(
                planoConta,
                usuario.getPerfil(),
                usuario.isAutorizadoConteudoAdulto(),
                filme.getPlanoMinimo(),
                filme.getClassificacaoEtaria()
        );

        if (permitido) {
            return;
        }

        // Informa o motivo do bloqueio sem registrar uma visualização.
        String mensagem = !planoConta.permiteAcesso(filme.getPlanoMinimo())
                ? "O plano da conta não permite assistir a este filme."
                : "O perfil do usuário não permite assistir a este filme.";

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                mensagem
        );
    }

    private void validarDuracao(int duracao) {
        if (duracao < 0 || duracao > 10) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O filme deve possuir duração entre 0 e 10 segundos."
            );
        }
    }

    private ResponseStatusException sessaoInvalida() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Sessão inválida. Faça login novamente."
        );
    }
}