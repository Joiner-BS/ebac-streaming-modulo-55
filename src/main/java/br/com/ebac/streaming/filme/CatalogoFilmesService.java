package br.com.ebac.streaming.filme;

import br.com.ebac.streaming.dominio.PoliticaAcesso;
import br.com.ebac.streaming.dominio.Plano;

import br.com.ebac.streaming.usuario.Usuario;
import br.com.ebac.streaming.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CatalogoFilmesService {

    private final UsuarioRepository usuarioRepository;
    private final FilmeRepository filmeRepository;
    private final PoliticaAcesso politicaAcesso;

    public CatalogoFilmesService(
            UsuarioRepository usuarioRepository,
            FilmeRepository filmeRepository,
            PoliticaAcesso politicaAcesso
    ) {
        this.usuarioRepository = usuarioRepository;
        this.filmeRepository = filmeRepository;
        this.politicaAcesso = politicaAcesso;
    }

    @Transactional(readOnly = true)
    public List<FilmeDisponivelResponse> listarDisponiveis(Long usuarioId) {

        // Confirma que o usuário ainda existe.
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Sessão inválida. Faça login novamente."
                        )
                );

        // O plano pertence à conta e também vale para seus vinculados.
        // O relacionamento LAZY é acessado dentro desta transação.
        Plano planoConta = usuario.getConta().getPlano();

        return filmeRepository.findAll()
                .stream()

                // Um filme precisa ser permitido tanto pelo plano
                // quanto pelo perfil e pela autorização do usuário.
                .filter(filme -> politicaAcesso.podeAssistir(
                        planoConta,
                        usuario.getPerfil(),
                        usuario.isAutorizadoConteudoAdulto(),
                        filme.getPlanoMinimo(),
                        filme.getClassificacaoEtaria()
                ))

                // A resposta é montada sem expor as entidades JPA.
                .map(filme -> new FilmeDisponivelResponse(
                        filme.getTitulo(),
                        planoConta == Plano.PREMIUM
                                ? null
                                : filme.getPlanoMinimo()
                ))
                .toList();
    }
}