package br.com.nassautickets.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca uma rota como protegida. Exige token JWT válido e, se "roles" for informado,
 * que o perfil do usuário esteja na lista. Rotas sem @Auth são públicas.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Auth {
    String[] roles() default {};
}
