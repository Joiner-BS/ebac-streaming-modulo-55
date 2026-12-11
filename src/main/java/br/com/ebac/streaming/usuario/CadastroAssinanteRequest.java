package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Plano;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dados recebidos para criar um assinante e sua conta.
 * Perfil e tipo serão determinados pela aplicação.
 */
public record CadastroAssinanteRequest(

        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 100)
        String nome,

        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "O e-mail deve ser válido.")
        @Size(max = 254)
        String email,

        @NotNull(message = "A idade é obrigatória.")
        @Min(value = 18, message = "O assinante deve ter pelo menos 18 anos.")
        Integer idade,

        @NotBlank(message = "A senha é obrigatória.")
        @Size(
                min = 8,
                max = 64,
                message = "A senha deve ter entre 8 e 64 caracteres."
        )
        String senha,

        @NotNull(message = "O plano é obrigatório.")
        Plano plano
) {
}