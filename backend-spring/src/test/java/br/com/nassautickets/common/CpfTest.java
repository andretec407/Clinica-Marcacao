package br.com.nassautickets.common;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CpfTest {
    @Test
    void validaCpfComPontuacao() {
        assertTrue(Cpf.isValid("529.982.247-25"));
    }

    @Test
    void rejeitaDigitosRepetidosEVerificadorInvalido() {
        assertFalse(Cpf.isValid("111.111.111-11"));
        assertFalse(Cpf.isValid("529.982.247-24"));
    }
}
