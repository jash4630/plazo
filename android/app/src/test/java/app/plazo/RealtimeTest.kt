package app.plazo

import app.plazo.data.Realtime
import app.plazo.data.Realtime.Event
import org.junit.Assert.assertEquals
import org.junit.Test

class RealtimeTest {
    @Test fun reconoceCambios() =
        assertEquals(Event.CHANGE, Realtime.read("""{"topic":"realtime:jashflow","event":"postgres_changes","payload":{"ids":[1],"data":{"table":"tasks"}},"ref":null}"""))

    @Test fun distingueSuscripcionCorrectaYFallida() {
        assertEquals(Event.READY, Realtime.read("""{"event":"system","payload":{"status":"ok","extension":"postgres_changes"}}"""))
        assertEquals(Event.ERROR, Realtime.read("""{"event":"system","payload":{"status":"error"}}"""))
        assertEquals(Event.ERROR, Realtime.read("""{"event":"phx_reply","payload":{"status":"error","response":{}},"ref":"1"}"""))
    }

    @Test fun ignoraElResto() {
        assertEquals(Event.OTHER, Realtime.read("""{"event":"phx_reply","payload":{"status":"ok","response":{}},"ref":"1"}"""))
        assertEquals(Event.OTHER, Realtime.read("no es json"))
    }
}
