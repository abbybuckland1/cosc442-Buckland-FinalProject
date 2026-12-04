package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CommandCodecTest {

    @ParameterizedTest
    @CsvSource({
        "'  M:NORTH_EAST  ', M:NORTH_EAST",
        "W, W", "F, F", "G, G",
        "S:D, S:D", "S:U, S:U", "S, S:U", "S:legacy, S:U",
        "X:*, X:*", "X:SOUTH, X:SOUTH",
        "R:2, R:2", "U:+3, U:3", "T:-1, T:-1"
    })
    void decodesTimedCommandsWithTheirRecordedOperands(String token, String expectedEncoding) {
        assertEquals(expectedEncoding, CommandCodec.decode(token).encode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"BUY:2", "SELL:3", "PERK:EXAMPLE", "SHOP:CLOSE"})
    void menuActionsAreNotTimedCommands(String token) {
        assertNull(CommandCodec.decode(token));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "   ", "UNKNOWN", "M", "M:", "M:UP", "X", "X:", "X:UP",
        "R", "R:", "U", "U:abc", "T", "T:2147483648"
    })
    void rejectsMalformedTimedTokensWithDecoderContext(String token) {
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> CommandCodec.decode(token));

        assertEquals("Malformed token '" + token + "'", error.getMessage());
    }
}
