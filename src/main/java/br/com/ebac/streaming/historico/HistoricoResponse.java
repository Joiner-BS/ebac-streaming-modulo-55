package br.com.ebac.streaming.historico;

import java.util.List;

// Contrato explícito da paginação, sem expor a implementação de Page.
public record HistoricoResponse(
        List<HistoricoItemResponse> conteudo,
        int pagina,
        int tamanho,
        long totalElementos,
        int totalPaginas
) {
}