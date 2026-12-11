package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;
import br.com.ebac.streaming.conta.Conta;
import br.com.ebac.streaming.conta.ContaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Coordena o cadastro de usuários e suas contas.
 */
@Service
public class CadastroUsuarioService {

    private final ContaRepository contaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public CadastroUsuarioService(
            ContaRepository contaRepository,
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder) {

        this.contaRepository = contaRepository;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Cria a conta e seu assinante na mesma transação.
     * Uma falha que provoque rollback desfaz as gravações.
     */
    @Transactional
    public Usuario cadastrarAssinante(CadastroAssinanteRequest dados) {

        // Confere as regras antes de acessar os repositórios.
        validarCadastroAssinante(dados);

        // Utiliza o mesmo formato na consulta e no armazenamento.
        String email = dados.email().toLowerCase(Locale.ROOT);

        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "E-mail já cadastrado."
            );
        }

        // A senha original não será armazenada.
        String senhaHash = passwordEncoder.encode(dados.senha());

        // Primeiro persiste a conta que será referenciada pelo usuário.
        Conta conta = contaRepository.save(
                new Conta(dados.plano())
        );

        Usuario assinante = new Usuario(
                dados.nome(),
                email,
                dados.idade(),
                senhaHash,
                TipoUsuario.ASSINANTE,
                Perfil.porIdade(dados.idade()),
                false,
                conta
        );

        return usuarioRepository.save(assinante);
    }

    /**
     * Adiciona um usuário à conta do assinante solicitante.
     *
     * O ID do solicitante será obtido da identidade autenticada.
     * O bloqueio da conta permanece até o término da transação.
     */
    @Transactional
    public Usuario cadastrarVinculado(
            Long solicitanteId,
            CadastroVinculadoRequest dados) {

        if (dados.idade() == null || dados.idade() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A idade deve ser informada e não pode ser negativa."
            );
        }

        if (dados.senha()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A senha deve ter no máximo 72 bytes em UTF-8."
            );
        }

        // Identifica quem está solicitando a inclusão.
        Usuario solicitante = usuarioRepository.findById(solicitanteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário solicitante não encontrado."
                ));

        // Somente o assinante pode administrar usuários da conta.
        if (solicitante.getTipo() != TipoUsuario.ASSINANTE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Somente o assinante pode adicionar usuários."
            );
        }

        // A conta vem do solicitante, não do corpo da requisição.
        Long contaId = solicitante.getConta().getId();

        Conta conta = contaRepository.buscarPorIdComBloqueio(contaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Conta não encontrada."
                ));

        // Conta apenas os usuários adicionais, excluindo o assinante.
        long quantidadeAtual =
                usuarioRepository.countByContaIdAndTipo(
                        contaId,
                        TipoUsuario.NAO_ASSINANTE
                );

        if (quantidadeAtual >= conta.getPlano().limiteVinculados()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O limite de usuários vinculados do plano foi atingido."
            );
        }

        String email = dados.email().toLowerCase(Locale.ROOT);

        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "E-mail já cadastrado."
            );
        }

        String senhaHash = passwordEncoder.encode(dados.senha());

        Usuario vinculado = new Usuario(
                dados.nome(),
                email,
                dados.idade(),
                senhaHash,
                TipoUsuario.NAO_ASSINANTE,
                Perfil.porIdade(dados.idade()),
                dados.autorizadoConteudoAdulto(),
                conta
        );

        return usuarioRepository.save(vinculado);
    }


    /**
     * Regras de cadastro que precisam valer também
     * quando o serviço é chamado diretamente.
     */
    private void validarCadastroAssinante(
            CadastroAssinanteRequest dados) {

        if (dados.idade() == null || dados.idade() < 18) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O assinante deve ter pelo menos 18 anos."
            );
        }

        if (dados.plano() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O plano é obrigatório."
            );
        }

        // Complementa a validação de caracteres declarada no DTO.
        if (dados.senha()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A senha deve ter no máximo 72 bytes em UTF-8."
            );
        }
    }
}