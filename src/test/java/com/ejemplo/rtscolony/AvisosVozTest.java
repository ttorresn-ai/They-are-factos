package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AvisosVozTest {
    @Test
    void primeraHordaSeAceptaYLaRepeticionEsperaAlMinuto() {
        AvisosVoz.Reglas reglas = new AvisosVoz.Reglas();
        assertTrue(reglas.permiteHorda(VozEpica.Aviso.HORDA_1, 0));
        assertFalse(reglas.permiteHorda(VozEpica.Aviso.HORDA_1, 600));
        assertTrue(reglas.permiteHorda(VozEpica.Aviso.HORDA_1, 1200));
    }

    @Test
    void laHordaInminenteEscalaAunqueLaPrimeraAvisaraHacePoco() {
        AvisosVoz.Reglas reglas = new AvisosVoz.Reglas();
        assertTrue(reglas.permiteHorda(VozEpica.Aviso.HORDA_1, 100));
        assertTrue(reglas.permiteHorda(VozEpica.Aviso.HORDA_2, 160));
        assertFalse(reglas.permiteHorda(VozEpica.Aviso.HORDA_2, 400));
        assertTrue(reglas.permiteHorda(VozEpica.Aviso.HORDA_2, 1360));
    }

    @Test
    void laHordaLejanaNoSeCuelaTrasLaInminente() {
        AvisosVoz.Reglas reglas = new AvisosVoz.Reglas();
        assertTrue(reglas.permiteHorda(VozEpica.Aviso.HORDA_2, 0));
        assertFalse(reglas.permiteHorda(VozEpica.Aviso.HORDA_1, 300));
        assertTrue(reglas.permiteHorda(VozEpica.Aviso.HORDA_1, 1200));
    }

    @Test
    void victoriaYDerrotaNoSeRepitenEnElMismoGolpe() {
        AvisosVoz.Reglas reglas = new AvisosVoz.Reglas();
        assertTrue(reglas.permiteEvento(VozEpica.Aviso.VICTORIA, 0));
        assertFalse(reglas.permiteEvento(VozEpica.Aviso.DERROTA, 50));
        assertTrue(reglas.permiteEvento(VozEpica.Aviso.DERROTA, 100));
    }

    @Test
    void hordaYEventoNoAceptanAvisosDelOtroTipo() {
        AvisosVoz.Reglas reglas = new AvisosVoz.Reglas();
        assertFalse(reglas.permiteHorda(VozEpica.Aviso.VICTORIA, 0));
        assertFalse(reglas.permiteHorda(VozEpica.Aviso.DERROTA, 0));
        assertFalse(reglas.permiteEvento(VozEpica.Aviso.HORDA_1, 0));
        assertFalse(reglas.permiteEvento(VozEpica.Aviso.HORDA_2, 0));
        assertFalse(reglas.permiteHorda(VozEpica.Aviso.INVESTIGACION, 0));
        assertFalse(reglas.permiteEvento(VozEpica.Aviso.NIDO, 0));
        assertFalse(reglas.permiteHito(VozEpica.Aviso.HORDA_1, 0));
        assertFalse(reglas.permiteHito(VozEpica.Aviso.VICTORIA, 0));
        assertFalse(reglas.permiteNoche(VozEpica.Aviso.HORDA_1, 0));
    }

    @Test
    void investigacionNidoYHordaContenidaCompartenEnfriamiento() {
        AvisosVoz.Reglas reglas = new AvisosVoz.Reglas();
        assertTrue(reglas.permiteHito(VozEpica.Aviso.INVESTIGACION, 0));
        assertFalse(reglas.permiteHito(VozEpica.Aviso.NIDO, 300));
        assertFalse(reglas.permiteHito(VozEpica.Aviso.HORDA_CONTENIDA, 599));
        assertTrue(reglas.permiteHito(VozEpica.Aviso.NIDO, 600));
        assertFalse(reglas.permiteHito(VozEpica.Aviso.INVESTIGACION, 1199));
        assertTrue(reglas.permiteHito(VozEpica.Aviso.HORDA_CONTENIDA, 1200));
    }

    @Test
    void primeraNocheSuenaUnaVezAlDiaDeJuego() {
        AvisosVoz.Reglas reglas = new AvisosVoz.Reglas();
        assertTrue(reglas.permiteNoche(VozEpica.Aviso.PRIMERA_NOCHE, 0));
        assertFalse(reglas.permiteNoche(VozEpica.Aviso.PRIMERA_NOCHE, 12000));
        assertTrue(reglas.permiteNoche(VozEpica.Aviso.PRIMERA_NOCHE, 24000));
    }

    @Test
    void laNocheEmpiezaAlAtardecerYTerminaAlAmanecer() {
        assertFalse(AvisosVoz.Reglas.esNoche(0));
        assertFalse(AvisosVoz.Reglas.esNoche(12999));
        assertTrue(AvisosVoz.Reglas.esNoche(13000));
        assertTrue(AvisosVoz.Reglas.esNoche(18000));
        assertTrue(AvisosVoz.Reglas.esNoche(22999));
        assertFalse(AvisosVoz.Reglas.esNoche(23000));
        assertFalse(AvisosVoz.Reglas.esNoche(24000));
        assertTrue(AvisosVoz.Reglas.esNoche(37000));
        assertFalse(AvisosVoz.Reglas.esNoche(-1));
    }
}
