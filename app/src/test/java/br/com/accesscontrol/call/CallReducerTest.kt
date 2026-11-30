package br.com.accesscontrol.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallReducerTest {
    private val id = "c1"

    private fun ringing(): CallState.Ringing =
        CallReducer.reduce(CallState.Idle, CallEvent.Incoming(id, nowMs = 1_000, timeoutMs = 30_000)).state as CallState.Ringing

    private fun connected(): CallState = CallReducer.reduce(ringing(), CallEvent.Connected(id)).state

    private fun CallState.go(vararg e: CallEvent): Transition {
        var t = Transition(this)
        e.forEach { t = CallReducer.reduce(t.state, it) }
        return t
    }

    @Test fun incoming_rings_shows_ui_and_answers_silently() {
        val t = CallReducer.reduce(CallState.Idle, CallEvent.Incoming(id, 0, 30_000))
        assertTrue(t.state is CallState.Ringing)
        assertTrue(t.effects.contains(CallEffect.Ringing180(id)))
        assertTrue(t.effects.contains(CallEffect.StartRinger))
        assertTrue(t.effects.contains(CallEffect.ShowCallUi(id)))
        assertTrue(t.effects.contains(CallEffect.AnswerSilently(id)))
        val c = (t.state as CallState.Ringing).call
        assertFalse("áudio começa mudo", c.listening || c.talking)
    }

    @Test fun second_call_during_active_call_gets_busy() {
        val t = CallReducer.reduce(ringing(), CallEvent.Incoming("c2", 2_000, 30_000))
        assertEquals(id, (t.state as CallState.Ringing).call.callId)
        assertEquals(listOf(CallEffect.Reject("c2", busy = true)), t.effects)
    }

    @Test fun listen_stops_ring_and_enables_speaker_only() {
        val t = connected().go(CallEvent.ToggleListen)
        val c = (t.state as CallState.Ringing).call
        assertTrue(c.listening); assertFalse(c.talking); assertFalse(c.ringOn)
        assertTrue(t.effects.contains(CallEffect.StopRinger))
        assertTrue(t.effects.contains(CallEffect.SetAudio(id, speaker = true, mic = false)))
    }

    @Test fun talk_opens_mic_and_speaker() {
        val t = connected().go(CallEvent.ToggleTalk)
        val c = (t.state as CallState.Ringing).call
        assertTrue(c.talking && c.listening)
        assertTrue(t.effects.contains(CallEffect.SetAudio(id, speaker = true, mic = true)))
    }

    @Test fun listen_off_also_closes_mic() {
        val t = connected().go(CallEvent.ToggleTalk, CallEvent.ToggleListen)
        val c = (t.state as CallState.Ringing).call
        assertFalse(c.listening || c.talking)
        assertTrue(t.effects.contains(CallEffect.SetAudio(id, speaker = false, mic = false)))
    }

    @Test fun decline_hangs_up_without_door_command() {
        val t = connected().go(CallEvent.Decline)
        assertEquals(Outcome.DECLINED, (t.state as CallState.Finished).outcome)
        assertTrue(t.effects.contains(CallEffect.Hangup(id)))
        assertTrue(t.effects.none { it is CallEffect.SendDoorCommand })
    }

    @Test fun open_requires_confirmation() {
        val t = connected().go(CallEvent.AskOpen)
        assertTrue((t.state as CallState.Ringing).call.confirmSheet)
        assertTrue(t.effects.none { it is CallEffect.SendDoorCommand })
        val c = t.state.go(CallEvent.CancelOpen)
        assertFalse((c.state as CallState.Ringing).call.confirmSheet)
        assertTrue(c.effects.none { it is CallEffect.SendDoorCommand })
    }

    @Test fun confirm_sends_door_command_once() {
        val t = connected().go(CallEvent.AskOpen, CallEvent.ConfirmOpen)
        assertTrue(t.effects.contains(CallEffect.SendDoorCommand(id)))
        assertEquals(DoorPhase.Sending, (t.state as CallState.Ringing).call.door)
        // Duplo toque / debounce: nada novo é enviado.
        val again = t.state.go(CallEvent.AskOpen, CallEvent.ConfirmOpen)
        assertTrue(again.effects.none { it is CallEffect.SendDoorCommand })
    }

    @Test fun confirm_blocked_without_established_call() {
        val t = ringing().go(CallEvent.AskOpen, CallEvent.ConfirmOpen)
        val c = (t.state as CallState.Ringing).call
        assertTrue(c.door is DoorPhase.Failed)
        assertTrue(t.effects.none { it is CallEffect.SendDoorCommand })
    }

    @Test fun door_success_is_command_sent_not_confirmed_and_hangs_up_after_delay() {
        val t = connected().go(CallEvent.AskOpen, CallEvent.ConfirmOpen, CallEvent.DoorResult(id, true, null, 2_000))
        val f = t.state as CallState.Finished
        assertEquals(Outcome.DOOR_COMMAND_SENT, f.outcome)
        assertTrue(t.effects.contains(CallEffect.Hangup(id, 2_000)))
        assertTrue(t.effects.any { it is CallEffect.Record && it.outcome == Outcome.DOOR_COMMAND_SENT })
    }

    @Test fun door_failure_allows_retry_while_call_active() {
        val failed = connected().go(CallEvent.AskOpen, CallEvent.ConfirmOpen, CallEvent.DoorResult(id, false, "falhou", 0))
        assertTrue((failed.state as CallState.Ringing).call.door is DoorPhase.Failed)
        val retry = failed.state.go(CallEvent.ConfirmOpen)
        assertTrue(retry.effects.contains(CallEffect.SendDoorCommand(id)))
    }

    @Test fun timeout_becomes_missed() {
        val t = connected().go(CallEvent.Tick(1_000 + 30_000))
        val f = t.state as CallState.Finished
        assertEquals(Outcome.MISSED, f.outcome)
        assertEquals(30, f.durationSec)
        assertTrue(t.effects.contains(CallEffect.Hangup(id)))
        assertTrue(t.effects.contains(CallEffect.Release(id)))
    }

    @Test fun no_timeout_while_door_command_in_flight() {
        val t = connected().go(CallEvent.AskOpen, CallEvent.ConfirmOpen, CallEvent.Tick(1_000 + 60_000))
        assertTrue(t.state is CallState.Ringing)
    }

    @Test fun remote_hangup_before_decision() {
        val t = connected().go(CallEvent.Ended(id, 5_000))
        assertEquals(Outcome.REMOTE_ENDED, (t.state as CallState.Finished).outcome)
        assertTrue(t.effects.contains(CallEffect.Release(id)))
        assertTrue(t.effects.none { it is CallEffect.Hangup })
    }

    @Test fun ended_after_finish_only_releases() {
        val sent = connected().go(CallEvent.AskOpen, CallEvent.ConfirmOpen, CallEvent.DoorResult(id, true, null, 1_000))
        val t = sent.state.go(CallEvent.Ended(id, 9_000))
        assertEquals(sent.state, t.state)
        assertEquals(listOf(CallEffect.Release(id)), t.effects)
    }

    @Test fun ring_toggle_mutes_and_restarts() {
        val muted = connected().go(CallEvent.ToggleRingSound)
        assertTrue(muted.effects.contains(CallEffect.StopRinger))
        val on = muted.state.go(CallEvent.ToggleRingSound)
        assertTrue(on.effects.contains(CallEffect.StartRinger))
    }

    @Test fun new_call_after_result_is_accepted() {
        val done = connected().go(CallEvent.Decline)
        val t = done.state.go(CallEvent.Incoming("c2", 50_000, 30_000))
        assertEquals("c2", (t.state as CallState.Ringing).call.callId)
    }

    @Test fun seconds_left_counts_down() {
        val t = ringing().go(CallEvent.Tick(1_000 + 12_500))
        assertEquals(18, (t.state as CallState.Ringing).call.secondsLeft)
    }
}
