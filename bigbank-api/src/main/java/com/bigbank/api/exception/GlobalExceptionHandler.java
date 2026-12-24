package com.bigbank.api.exception;

import com.bigbank.application.exception.AcessoNegadoException;
import com.bigbank.application.exception.AutenticacaoException;
import com.bigbank.application.exception.ConflitoNegocioException;
import com.bigbank.application.exception.RecursoNaoEncontradoException;
import com.bigbank.domain.exception.LimiteExcedidoException;
import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.SaldoInsuficienteException;
import com.bigbank.domain.exception.ValidacaoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Converte exceções de domínio, aplicação e validação para respostas padronizadas RFC 9457 (Problem Details).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ValidacaoException.class)
    public ProblemDetail handleValidacao(ValidacaoException ex) {
        return criarProblem(HttpStatus.BAD_REQUEST, "Erro de validação", ex.getMessage(), "validacao");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleBeanValidation(MethodArgumentNotValidException ex) {
        Map<String, String> erros = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fe -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "inválido",
                        (a, _) -> a
                ));
        ProblemDetail problem = criarProblem(
                HttpStatus.BAD_REQUEST,
                "Dados da requisição inválidos",
                "Um ou mais campos falharam na validação.",
                "validacao-campos"
        );
        problem.setProperty("campos", erros);
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTipoParametroInvalido(MethodArgumentTypeMismatchException ex) {
        String detalhe = "Valor inválido para o parâmetro '" + ex.getName() + "'.";
        return criarProblem(HttpStatus.BAD_REQUEST, "Parâmetro inválido", detalhe, "validacao-parametro");
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleMethodValidation(HandlerMethodValidationException ex) {
        return criarProblem(
                HttpStatus.BAD_REQUEST,
                "Parâmetros da requisição inválidos",
                "Um ou mais parâmetros falharam na validação.",
                "validacao-parametro"
        );
    }

    @ExceptionHandler(AutenticacaoException.class)
    public ProblemDetail handleAutenticacao(AutenticacaoException ex) {
        return criarProblem(HttpStatus.UNAUTHORIZED, "Falha de autenticação", ex.getMessage(), "autenticacao");
    }

    @ExceptionHandler({AccessDeniedException.class, AcessoNegadoException.class})
    public ProblemDetail handleAcessoNegado(RuntimeException ex) {
        return criarProblem(HttpStatus.FORBIDDEN, "Acesso negado", ex.getMessage(), "acesso-negado");
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail handleNaoEncontrado(RecursoNaoEncontradoException ex) {
        return criarProblem(HttpStatus.NOT_FOUND, "Recurso não encontrado", ex.getMessage(), "nao-encontrado");
    }

    @ExceptionHandler(ConflitoNegocioException.class)
    public ProblemDetail handleConflito(ConflitoNegocioException ex) {
        return criarProblem(HttpStatus.CONFLICT, "Conflito de negócio", ex.getMessage(), "conflito");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleIntegridadeDados(DataIntegrityViolationException ex) {
        return criarProblem(
                HttpStatus.CONFLICT,
                "Conflito de integridade",
                "Operação viola restrição de integridade de dados.",
                "conflito"
        );
    }

    @ExceptionHandler({
            SaldoInsuficienteException.class,
            LimiteExcedidoException.class,
            RegraNegocioException.class
    })
    public ProblemDetail handleRegraNegocio(RuntimeException ex) {
        return criarProblem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "Regra de negócio violada",
                ex.getMessage(),
                "regra-negocio"
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleCorpoInvalido(HttpMessageNotReadableException ex) {
        return criarProblem(
                HttpStatus.BAD_REQUEST,
                "Corpo da requisição inválido",
                "Não foi possível interpretar o JSON enviado.",
                "validacao"
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleErroInterno(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            return ResponseEntity.status(errorResponse.getStatusCode()).body(errorResponse.getBody());
        }
        log.error("Erro interno inesperado ao processar a solicitação.", ex);
        ProblemDetail problem = criarProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Erro interno",
                "Erro interno ao processar a solicitação.",
                "erro-interno"
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    private static ProblemDetail criarProblem(HttpStatus status, String title, String detail, String slug) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://bigbank.dev/errors/" + slug));
        return problem;
    }
}
