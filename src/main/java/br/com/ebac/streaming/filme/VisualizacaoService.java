package br.com.ebac.streaming.filme;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.TimeUnit;

@Service
public class VisualizacaoService {

    private final RegistroVisualizacaoService registroVisualizacaoService;

    public VisualizacaoService(
            RegistroVisualizacaoService registroVisualizacaoService
    ) {
        this.registroVisualizacaoService = registroVisualizacaoService;
    }

    public AssistirFilmeResponse assistir(Long usuarioId, Long filmeId) {

        // A primeira transação termina antes de começar a espera.
        int duracao = registroVisualizacaoService.validarEObterDuracao(
                usuarioId,
                filmeId
        );

        try {
            // Simulação exigida pelo exercício, limitada a dez segundos.
            TimeUnit.SECONDS.sleep(duracao);
        } catch (InterruptedException exception) {
            // Preserva o sinal de interrupção e não registra o filme.
            Thread.currentThread().interrupt();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "A visualização foi interrompida. Tente novamente."
            );
        }

        // Uma nova transação confere as permissões e registra a conclusão.
        return registroVisualizacaoService.registrar(
                usuarioId,
                filmeId,
                duracao
        );
    }
}