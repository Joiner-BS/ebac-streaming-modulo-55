package br.com.ebac.streaming.filme;

// Resposta enviada somente após a conclusão da visualização.
public record AssistirFilmeResponse(
        String mensagem,
        Long filmeId,
        String titulo,
        int duracaoSegundos
) {
}