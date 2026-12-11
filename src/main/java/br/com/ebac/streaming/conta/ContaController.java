package br.com.ebac.streaming.conta;

import br.com.ebac.streaming.dominio.Plano;

import br.com.ebac.streaming.autenticacao.UsuarioSessaoService;
import br.com.ebac.streaming.usuario.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ContaController {

    private final CadastroUsuarioService cadastroUsuarioService;
    private final GerenciamentoContaService gerenciamentoContaService;
    private final UsuarioSessaoService usuarioSessaoService;

    public ContaController(
            CadastroUsuarioService cadastroUsuarioService,
            GerenciamentoContaService gerenciamentoContaService,
            UsuarioSessaoService usuarioSessaoService
    ) {
        this.cadastroUsuarioService = cadastroUsuarioService;
        this.gerenciamentoContaService = gerenciamentoContaService;
        this.usuarioSessaoService = usuarioSessaoService;
    }

    @PostMapping("/contas")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrarConta(
            @Valid @RequestBody CadastroAssinanteRequest dados
    ) {
        // O cadastro público cria uma conta e seu assinante.
        Usuario usuario = cadastroUsuarioService.cadastrarAssinante(dados);

        return UsuarioResponse.de(usuario);
    }

    @PostMapping("/conta/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrarVinculado(
            Authentication authentication,
            @Valid @RequestBody CadastroVinculadoRequest dados
    ) {
        // O solicitante é identificado pela sessão, nunca pelo corpo da requisição.
        Long solicitanteId = usuarioSessaoService.idAtual(authentication);

        Usuario usuario = cadastroUsuarioService.cadastrarVinculado(
                solicitanteId,
                dados
        );

        return UsuarioResponse.de(usuario);
    }

    @DeleteMapping("/conta/usuarios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerVinculado(
            Authentication authentication,
            @PathVariable("id") Long vinculadoId
    ) {
        Long solicitanteId = usuarioSessaoService.idAtual(authentication);

        gerenciamentoContaService.removerVinculado(
                solicitanteId,
                vinculadoId
        );
    }

    @PatchMapping("/conta/plano")
    public ContaResponse migrarPlano(
            Authentication authentication,
            @Valid @RequestBody MigracaoPlanoRequest dados
    ) {
        Long solicitanteId = usuarioSessaoService.idAtual(authentication);

        Conta conta = gerenciamentoContaService.migrarPlano(
                solicitanteId,
                dados.plano()
        );

        return new ContaResponse(conta.getId(), conta.getPlano());
    }

    @DeleteMapping("/conta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void encerrarConta(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        Long solicitanteId = usuarioSessaoService.idAtual(authentication);

        // A sessão só é encerrada depois de a exclusão terminar com sucesso.
        gerenciamentoContaService.encerrarConta(solicitanteId);

        new SecurityContextLogoutHandler().logout(
                request,
                response,
                authentication
        );
    }

    public record ContaResponse(
            Long id,
            Plano plano
    ) {
    }
}