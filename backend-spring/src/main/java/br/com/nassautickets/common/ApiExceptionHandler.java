package br.com.nassautickets.common;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Converte qualquer erro no formato JSON {"message": "..."} usado pelo front-end. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, String>> handleApi(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(DataAccessResourceFailureException.class)
    public ResponseEntity<Map<String, String>> handleDatabaseDown(DataAccessResourceFailureException ex) {
        log.error("Banco de dados indisponível", ex);
        return ResponseEntity.status(503)
                .body(Map.of("message", "Banco de dados indisponível. Tente novamente em instantes."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex) {
        log.error("Erro inesperado", ex);
        return ResponseEntity.status(500).body(Map.of("message", "Erro interno do servidor."));
    }

    // Erros do próprio Spring MVC (404, 405, 400, 413...) também saem como {"message": "..."}.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        return ResponseEntity.status(statusCode).body(Map.of("message", messageFor(statusCode.value())));
    }

    private static String messageFor(int status) {
        return switch (status) {
            case 400 -> "Requisição inválida.";
            case 404 -> "Recurso não encontrado.";
            case 405 -> "Método não permitido.";
            case 413 -> "Arquivo muito grande. O limite é 5 MB.";
            case 415 -> "Tipo de conteúdo não suportado.";
            default -> "Não foi possível concluir a operação.";
        };
    }
}
