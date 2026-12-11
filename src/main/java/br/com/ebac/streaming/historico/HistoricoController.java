package br.com.ebac.streaming.historico;

import br.com.ebac.streaming.autenticacao.UsuarioSessaoService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/historico")
public class HistoricoController {

    private final UsuarioSessaoService usuarioSessaoService;
    private final HistoricoService historicoService;

    public HistoricoController(
            UsuarioSessaoService usuarioSessaoService,
            HistoricoService historicoService
    ) {
        this.usuarioSessaoService = usuarioSessaoService;
        this.historicoService = historicoService;
    }

    @GetMapping
    public HistoricoResponse consultar(
            Authentication authentication,
            @RequestParam(name = "page", defaultValue = "0") int pagina,
            @RequestParam(name = "size", defaultValue = "20") int tamanho
    ) {
        // Não aceita um ID de usuário para consultar o histórico de terceiros.
        Long usuarioId = usuarioSessaoService.idAtual(authentication);

        return historicoService.consultar(
                usuarioId,
                pagina,
                tamanho
        );
    }
}