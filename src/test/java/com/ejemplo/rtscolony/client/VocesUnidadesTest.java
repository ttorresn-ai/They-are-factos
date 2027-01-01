package com.ejemplo.rtscolony.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ejemplo.rtscolony.UnitKind;
import org.junit.jupiter.api.Test;

/** T25: las unidades nuevas reutilizan perfiles de voz existentes sin regenerar audio. */
class VocesUnidadesTest {
    @Test
    void carabineroYcazadorReutilizanPerfilesExistentes() {
        String carabinero = VoiceLines.profile(UnitKind.CARABINERO);
        String cazador = VoiceLines.profile(UnitKind.CAZADOR);
        assertEquals(VoiceLines.profile(UnitKind.ASSAULT), carabinero); // soldado
        assertEquals(VoiceLines.profile(UnitKind.RIFLE), carabinero);
        assertEquals(VoiceLines.profile(UnitKind.SNIPER), cazador); // francotirador
        assertEquals(VoiceLines.profile(UnitKind.CROSSBOW), cazador);
        assertNotEquals(carabinero, cazador);
        assertFalse(carabinero.isBlank());
        assertFalse(cazador.isBlank());
    }

    @Test
    void perfilesReutilizadosTienenFrasesEnLosSeisEventos() {
        for (UnitKind kind : new UnitKind[] {UnitKind.CARABINERO, UnitKind.CAZADOR}) {
            VoiceLines.Line[][] events = VoiceLines.of(VoiceLines.profile(kind));
            assertEquals(6, events.length, kind.name());
            for (VoiceLines.Line[] event : events) {
                assertTrue(event.length > 0, kind.name());
                for (VoiceLines.Line line : event) {
                    assertFalse(line.text().isBlank(), kind.name());
                    assertTrue(line.millis() > 0, kind.name());
                }
            }
        }
    }
}
