package br.com.ebac.streaming.historico;

import java.time.Instant;

// Cada item representa uma visualização, incluindo repetições do mesmo filme.
public record HistoricoItemResponse(
        Long id,
        Long filmeId,
        String titulo,
        Instant assistidoEm
) {

    public static HistoricoItemResponse de(
            HistoricoVisualizacao historico
    ) {
        return new HistoricoItemResponse(
                historico.getId(),
                historico.getFilme().getId(),
                historico.getFilme().getTitulo(),
                historico.getAssistidoEm()
        );
    }
}
