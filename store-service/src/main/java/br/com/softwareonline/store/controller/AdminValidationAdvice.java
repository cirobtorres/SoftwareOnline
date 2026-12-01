package br.com.softwareonline.store.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Erros de Bean Validation dos endpoints do painel: o mesmo ProblemDetail do projeto, com a
 * propriedade "errors" (campo -> primeira mensagem, em pt-BR) para o formulário marcar cada campo.
 * Escopo restrito aos controllers do painel e precedência sobre o ApiExceptionHandler, para
 * não mudar as respostas das APIs públicas.
 */
@RestControllerAdvice(assignableTypes = {
        AdminProductController.class,
        AdminOrderController.class,
        AuthController.class,
        InvitationController.class,
        AdminLicenseKeyController.class
})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AdminValidationAdvice {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleInvalidBody(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Confira os campos destacados.");
        problem.setTitle("Dados inválidos");
        problem.setProperty("code", "VALIDATION_FAILED");
        problem.setProperty("errors", errors);
        return problem;
    }
}
