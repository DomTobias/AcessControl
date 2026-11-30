package br.com.accesscontrol.door

import br.com.accesscontrol.sip.DtmfMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DtmfCommandTest {
    @Test fun rfc2833_wraps_code_with_hash() {
        // Manual SS 5531/5541: "Senha DTMF 123, para realizar abertura digitar #123#".
        assertEquals("#123#", DtmfCommand.build("123", DtmfMode.RFC2833))
    }

    @Test fun sip_info_sends_code_as_is() {
        assertEquals("4821", DtmfCommand.build("4821", DtmfMode.SIP_INFO))
    }

    @Test fun rejects_invalid_codes() {
        assertThrows(IllegalArgumentException::class.java) { DtmfCommand.build("", DtmfMode.RFC2833) }
        assertThrows(IllegalArgumentException::class.java) { DtmfCommand.build("1234567890", DtmfMode.RFC2833) }
        assertThrows(IllegalArgumentException::class.java) { DtmfCommand.build("12a", DtmfMode.RFC2833) }
    }

    @Test fun hangup_waits_for_all_digits() {
        assertTrue(DtmfCommand.hangupDelayMs("#123456789#") > DtmfCommand.hangupDelayMs("#1#"))
    }
}
