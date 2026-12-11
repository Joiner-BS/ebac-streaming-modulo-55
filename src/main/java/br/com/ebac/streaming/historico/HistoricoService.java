package br.com.ebac.streaming.historico;

import br.com.ebac.streaming.usuario.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class HistoricoService {

    private final UsuarioRepository usuarioRepository;
    private final HistoricoVisualizacaoRepository historicoRepository;

    public HistoricoService(
            UsuarioRepository usuarioRepository,
            HistoricoVisualizacaoRepository historicoRepository
    ) {
        this.usuarioRepository = usuarioRepository;
        this.historicoRepository = historicoRepository;
    }

    @Transactional(readOnly = true)
    public HistoricoResponse consultar(
            Long usuarioId,
            int pagina,
            int tamanho
    ) {
        validarPaginacao(pagina, tamanho);

        if (!usuarioRepository.existsById(usuarioId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Sessão inválida. Faça login novamente."
            );
        }

        // O método do repositório fixa a ordem por data e depois por ID.
        // A consulta considera somente o usuário autenticado.
        Page<HistoricoVisualizacao> registros =
                historicoRepository.findByUsuarioIdOrderByAssistidoEmAscIdAsc(
                        usuarioId,
                        PageRequest.of(pagina, tamanho)
                );

        // O filme é acessado dentro da transação.
        // O EntityGraph existente no repositório carrega esse relacionamento.
        var conteudo = registros.getContent()
                .stream()
                .map(HistoricoItemResponse::de)
                .toList();

        return new HistoricoResponse(
                conteudo,
                registros.getNumber(),
                registros.getSize(),
                registros.getTotalElements(),
                registros.getTotalPages()
        );
    }

    private void validarPaginacao(int pagina, int tamanho) {
        if (pagina < 0 || tamanho < 1 || tamanho > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A página deve ser maior ou igual a zero "
                            + "e o tamanho deve estar entre 1 e 100."
            );
        }
    }
}