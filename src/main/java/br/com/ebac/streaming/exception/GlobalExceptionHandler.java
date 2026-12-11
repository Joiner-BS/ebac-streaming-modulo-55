package br.com.ebac.streaming.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErroResponse> tratarRegra(
            ResponseStatusException exception
    ) {
        String mensagem = exception.getReason() != null
                ? exception.getReason()
                : "Não foi possível concluir a operação.";

        return ResponseEntity.status(exception.getStatusCode())
                .body(new ErroResponse(mensagem, List.of()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErroResponse> tratarAutenticacao(
            AuthenticationException exception
    ) {
        // A mesma resposta é utilizada para e-mail inexistente e senha incorreta.
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ErroResponse(
                        "E-mail ou senha inválidos.",
                        List.of()
                ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResponse> tratarValidacao(
            MethodArgumentNotValidException exception
    ) {
        // Retorna somente nomes dos campos e mensagens, sem os valores recebidos.
        List<String> erros = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(erro ->
                        erro.getField() + ": " + erro.getDefaultMessage()
                )
                .distinct()
                .sorted()
                .toList();

        return ResponseEntity.badRequest()
                .body(new ErroResponse(
                        "Dados inválidos.",
                        erros
                ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResponse> tratarJsonInvalido(
            HttpMessageNotReadableException exception
    ) {
        return ResponseEntity.badRequest()
                .body(new ErroResponse(
                        "Corpo da requisição inválido. Confira os campos e seus tipos.",
                        List.of()
                ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErroResponse> tratarIntegridade(
            DataIntegrityViolationException exception
    ) {
        // Não expõe SQL, estrutura interna nem dados de autenticação.
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErroResponse(
                        "Os dados informados conflitam com os registros existentes.",
                        List.of()
                ));
    }

    public record ErroResponse(
            String mensagem,
            List<String> erros
    ) {
    }
}