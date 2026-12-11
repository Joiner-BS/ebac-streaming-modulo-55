package br.com.ebac.streaming.conta;

import br.com.ebac.streaming.dominio.Plano;
import jakarta.validation.constraints.NotNull;

// A identidade do solicitante virá da sessão, não deste DTO.
public record MigracaoPlanoRequest(

        @NotNull(message = "O novo plano é obrigatório.")
        Plano plano
) {
}