package br.com.ebac.streaming.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dados recebidos para adicionar um usuário à conta
 * do assinante autenticado.
 *
 * O cliente não informa conta, tipo ou perfil.
 */
public record CadastroVinculadoRequest(

        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 100)
        String nome,

        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "O e-mail deve ser válido.")
        @Size(max = 254)
        String email,

        @NotNull(message = "A idade é obrigatória.")
        @Min(value = 0, message = "A idade não pode ser negativa.")
        Integer idade,

        @NotBlank(message = "A senha é obrigatória.")
        @Size(
                min = 8,
                max = 64,
                message = "A senha deve ter entre 8 e 64 caracteres."
        )
        String senha,

        // Se não informado no JSON, assume false.
        boolean autorizadoConteudoAdulto
) {
}