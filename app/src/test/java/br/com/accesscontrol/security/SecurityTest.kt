package br.com.accesscontrol.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {
    @Test fun password_hash_verifies_and_rejects() {
        val h = PasswordHasher.hash("Rh".toCharArray(), iterations = 1_000)
        assertTrue(PasswordHasher.verify("Rh".toCharArray(), h))
        assertFalse(PasswordHasher.verify("rh".toCharArray(), h))
    }

    @Test fun validation_lists_field_names_not_values() {
        val p = ProvisionedConfig.validate("", 0, "1a", "", "", "12345678901", "", 5, "", "")
        assertEquals(10, p.size)
        assertTrue(p.none { it.contains("12345678901") })
    }

    @Test fun valid_config_has_no_problems() {
        val p = ProvisionedConfig.validate("192.168.0.10", 5060, "101", "aB3xY", "s3cr3t", "4821", "Rh", 30, "RH", "Porta do RH")
        assertTrue(p.isEmpty())
    }
}
