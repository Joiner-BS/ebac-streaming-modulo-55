package br.com.ebac.streaming.autenticacao;

import br.com.ebac.streaming.usuario.Usuario;
import br.com.ebac.streaming.usuario.UsuarioRepository;
import br.com.ebac.streaming.usuario.UsuarioResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UsuarioSessaoService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioSessaoService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    // Retorna somente o ID de um usuário que ainda existe no banco.
    @Transactional(readOnly = true)
    public Long idAtual(Authentication authentication) {
        return buscarUsuarioAtual(authentication).getId();
    }

    // Converte a entidade dentro da transação, permitindo acessar a conta LAZY.
    @Transactional(readOnly = true)
    public UsuarioResponse respostaAtual(Authentication authentication) {
        return UsuarioResponse.de(buscarUsuarioAtual(authentication));
    }

    private Usuario buscarUsuarioAtual(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw sessaoInvalida();
        }

        final Long usuarioId;

        try {
            // O principal criado na autenticação utiliza o ID como nome interno.
            usuarioId = Long.valueOf(authentication.getName());
        } catch (NumberFormatException exception) {
            throw sessaoInvalida();
        }

        return usuarioRepository.findById(usuarioId)
                .orElseThrow(this::sessaoInvalida);
    }

    private ResponseStatusException sessaoInvalida() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Sessão inválida. Faça login novamente."
        );
    }
}