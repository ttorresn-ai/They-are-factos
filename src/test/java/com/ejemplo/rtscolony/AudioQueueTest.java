package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AudioQueueTest {
    private static AudioQueue.Pedido tropa(String clave, String unidad, int evento, long duracion) {
        return AudioQueue.Pedido.tropa(clave, "voice.prueba." + clave, unidad, evento, duracion);
    }

    @Test
    void nuncaHayDosAvisosEpicosALaVezYElMasPrioritarioDesalojaAlViejo() {
        AudioQueue cola = new AudioQueue();
        assertTrue(cola.encolar(AudioQueue.Pedido.epica(VozEpica.Aviso.HORDA_1), 0).aceptado());
        assertFalse(cola.encolar(AudioQueue.Pedido.epica(VozEpica.Aviso.VICTORIA), 1000).aceptado());
        AudioQueue.Decision d = cola.encolar(AudioQueue.Pedido.epica(VozEpica.Aviso.HORDA_2), 2000);
        assertTrue(d.aceptado());
        assertEquals(1, d.cancelados().size());
        assertEquals("epica:HORDA_1", d.cancelados().get(0).pedido().clave());
        assertEquals(1, cola.cantidadActiva());
        long epicas = cola.activos().stream()
                .filter(a -> a.pedido().categoria() == AudioQueue.Categoria.EPICA).count();
        assertEquals(1, epicas);
    }

    @Test
    void laMismaAlertaNoSeRepiteEnElEnfriamientoNiMientrasSuena() {
        AudioQueue cola = new AudioQueue();
        AudioQueue.Pedido horda = AudioQueue.Pedido.epica(VozEpica.Aviso.HORDA_1);
        assertTrue(cola.encolar(horda, 0).aceptado());
        assertFalse(cola.encolar(horda, 1000).aceptado());
        assertFalse(cola.encolar(horda, 6500).aceptado()); // sigue sonando hasta 7200 ms
        assertTrue(cola.encolar(horda, 7300).aceptado());
        assertEquals("aviso.horda_1", horda.sonido());
        assertEquals(7200, horda.duracionMs());
    }

    @Test
    void laMismaFraseDeTropaRespetaElEnfriamientoPorClave() {
        AudioQueue cola = new AudioQueue();
        assertTrue(cola.encolar(tropa("linea", "A", 1, 1000), 0).aceptado());
        assertEquals(1, cola.cantidadActiva());
        assertFalse(cola.encolar(tropa("linea", "B", 2, 1000), 1000).aceptado());
        assertTrue(cola.encolar(tropa("linea", "B", 2, 1000), 6000).aceptado());
    }

    @Test
    void laMismaUnidadNoHablaDosVecesSeguidasAntesDelEnfriamiento() {
        AudioQueue cola = new AudioQueue();
        assertTrue(cola.encolar(tropa("u1", "U", 1, 500), 0).aceptado());
        assertFalse(cola.encolar(tropa("u2", "U", 2, 500), 100).aceptado()); // aún suena
        assertFalse(cola.encolar(tropa("u2", "U", 2, 500), 600).aceptado()); // sonó pero enfriamiento
        assertTrue(cola.encolar(tropa("u2", "U", 2, 500), 1200).aceptado());
    }

    @Test
    void elMismoEventoSeEnfriaAunqueSeaOtraUnidadYOtraFrase() {
        AudioQueue cola = new AudioQueue();
        assertTrue(cola.encolar(tropa("e1", "A", 1, 500), 0).aceptado());
        assertFalse(cola.encolar(tropa("e2", "B", 1, 500), 1000).aceptado());
        assertTrue(cola.encolar(tropa("e2", "B", 1, 500), 2500).aceptado());
    }

    @Test
    void maximoDosVocesYLaPrioridadDesalojaSoloALaMasFloja() {
        AudioQueue cola = new AudioQueue();
        assertTrue(cola.encolar(tropa("a", "A", 1, 1500), 0).aceptado()); // SELECT 15
        assertTrue(cola.encolar(tropa("b", "B", 5, 2000), 100).aceptado()); // PISSED 35
        assertEquals(2, cola.cantidadActiva());

        AudioQueue.Decision sube = cola.encolar(tropa("c", "C", 2, 2000), 200); // MOVE 20 > SELECT 15
        assertTrue(sube.aceptado());
        assertEquals(1, sube.cancelados().size());
        assertEquals("a", sube.cancelados().get(0).pedido().clave());
        assertEquals(2, cola.cantidadActiva());

        AudioQueue.Decision baja = cola.encolar(tropa("d", "D", 4, 2000), 300); // HOLD 15 < MOVE 20
        assertFalse(baja.aceptado());
        assertEquals(2, cola.cantidadActiva());

        AudioQueue.Decision derrota = cola.encolar(AudioQueue.Pedido.epica(VozEpica.Aviso.DERROTA), 400);
        assertTrue(derrota.aceptado());
        assertEquals(1, derrota.cancelados().size());
        assertEquals("c", derrota.cancelados().get(0).pedido().clave());
        assertTrue(cola.activos().stream().anyMatch(a -> a.pedido().categoria() == AudioQueue.Categoria.EPICA));
    }

    @Test
    void derrotaNoEsDesalojadaPorHordasNiPorTropas() {
        AudioQueue cola = new AudioQueue();
        assertTrue(cola.encolar(AudioQueue.Pedido.epica(VozEpica.Aviso.DERROTA), 0).aceptado());
        assertFalse(cola.encolar(AudioQueue.Pedido.epica(VozEpica.Aviso.HORDA_2), 500).aceptado());
        assertFalse(cola.encolar(AudioQueue.Pedido.epica(VozEpica.Aviso.HORDA_1), 600).aceptado());
        assertTrue(cola.encolar(tropa("grito", "A", 5, 1000), 700).aceptado()); // cabe junto a la épica
        assertFalse(cola.encolar(tropa("otro", "B", 2, 1000), 800).aceptado()); // llena: no desaloja la épica
        assertEquals(2, cola.cantidadActiva());
        assertTrue(cola.activos().stream().anyMatch(a -> a.pedido().clave().equals("epica:DERROTA")));
    }

    @Test
    void alTerminarUnAudioSeLiberaElHueco() {
        AudioQueue cola = new AudioQueue();
        assertTrue(cola.encolar(tropa("a", "A", 1, 1000), 0).aceptado());
        assertTrue(cola.encolar(tropa("b", "B", 5, 1000), 100).aceptado());
        assertEquals(2, cola.cantidadActiva());
        cola.expirar(1050); // termina la primera; la segunda sigue hasta 1100
        assertTrue(cola.encolar(tropa("c", "C", 2, 1000), 1050).aceptado());
        assertEquals(2, cola.cantidadActiva());
        cola.expirar(3000);
        assertEquals(0, cola.cantidadActiva());
    }

    @Test
    void prioridadesOrdenanDerrotaHordaAvisosYTropas() {
        assertTrue(AudioQueue.prioridad(VozEpica.Aviso.DERROTA) >= AudioQueue.prioridad(VozEpica.Aviso.HORDA_2));
        assertTrue(AudioQueue.prioridad(VozEpica.Aviso.HORDA_2) > AudioQueue.prioridad(VozEpica.Aviso.HORDA_1));
        assertTrue(AudioQueue.prioridad(VozEpica.Aviso.HORDA_1) > AudioQueue.prioridad(VozEpica.Aviso.VICTORIA));
        assertTrue(AudioQueue.prioridad(VozEpica.Aviso.VICTORIA) > AudioQueue.prioridad(VozEpica.Aviso.HORDA_CONTENIDA));
        assertTrue(AudioQueue.prioridad(VozEpica.Aviso.HORDA_CONTENIDA) > AudioQueue.prioridad(VozEpica.Aviso.NIDO));
        assertTrue(AudioQueue.prioridad(VozEpica.Aviso.NIDO) > AudioQueue.prioridad(VozEpica.Aviso.INVESTIGACION));
        assertTrue(AudioQueue.prioridad(VozEpica.Aviso.INVESTIGACION) > AudioQueue.prioridad(VozEpica.Aviso.PRIMERA_NOCHE));
        for (VozEpica.Aviso aviso : VozEpica.Aviso.values()) {
            assertTrue(AudioQueue.prioridad(aviso) > AudioQueue.prioridadTropa(5), "aviso " + aviso);
        }
        assertTrue(AudioQueue.prioridadTropa(5) > AudioQueue.prioridadTropa(0));
        assertTrue(AudioQueue.prioridadTropa(0) > AudioQueue.prioridadTropa(3));
        assertTrue(AudioQueue.prioridadTropa(3) > AudioQueue.prioridadTropa(2));
        assertTrue(AudioQueue.prioridadTropa(2) > AudioQueue.prioridadTropa(1));
        assertEquals(AudioQueue.prioridadTropa(1), AudioQueue.prioridadTropa(4));
    }
}
