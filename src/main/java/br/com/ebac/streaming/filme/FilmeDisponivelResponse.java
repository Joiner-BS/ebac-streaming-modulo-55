package br.com.ebac.streaming.filme;

import br.com.ebac.streaming.dominio.Plano;
import com.fasterxml.jackson.annotation.JsonInclude;

// Campos nulos são omitidos do JSON.
// Assim, o Premium recebe somente o título.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FilmeDisponivelResponse(
        String titulo,
        Plano planoMinimo
) {
}