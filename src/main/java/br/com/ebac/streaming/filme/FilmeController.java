package br.com.ebac.streaming.filme;

import br.com.ebac.streaming.autenticacao.UsuarioSessaoService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/filmes")
public class FilmeController {

    private final UsuarioSessaoService usuarioSessaoService;
    private final CatalogoFilmesService catalogoFilmesService;
    private final VisualizacaoService visualizacaoService;

    public FilmeController(
            UsuarioSessaoService usuarioSessaoService,
            CatalogoFilmesService catalogoFilmesService,
            VisualizacaoService visualizacaoService
    ) {
        this.usuarioSessaoService = usuarioSessaoService;
        this.catalogoFilmesService = catalogoFilmesService;
        this.visualizacaoService = visualizacaoService;
    }

    @GetMapping
    public List<FilmeDisponivelResponse> listarDisponiveis(
            Authentication authentication
    ) {
        Long usuarioId = usuarioSessaoService.idAtual(authentication);

        return catalogoFilmesService.listarDisponiveis(usuarioId);
    }

    @PostMapping("/{id}/assistir")
    public AssistirFilmeResponse assistir(
            Authentication authentication,
            @PathVariable("id") Long filmeId
    ) {
        // O cliente informa o filme, mas a identidade vem da sessão.
        Long usuarioId = usuarioSessaoService.idAtual(authentication);

        return visualizacaoService.assistir(usuarioId, filmeId);
    }
}
