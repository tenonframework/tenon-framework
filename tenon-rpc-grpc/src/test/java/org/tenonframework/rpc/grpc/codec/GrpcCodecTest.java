package org.tenonframework.rpc.grpc.codec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests ensuring codec failures never include raw request data in messages.
 *
 * @author Tang
 */
class GrpcCodecTest {

    @Test
    void doesNotEchoRawArgumentsOrResultsInFailureMessages() {
        GrpcCodec codec = new GrpcCodec();
        IllegalStateException args = assertThrows(IllegalStateException.class,
                () -> codec.decodeArguments("[\"jdbc:secret/password\"]", new Class<?>[]{Integer.class}));
        assertFalse(args.getMessage().contains("jdbc:secret/password"));
        assertTrue(args.getCause() != null);

        IllegalStateException result = assertThrows(IllegalStateException.class,
                () -> codec.decodeResult("\"top-secret-value\"", Integer.class));
        assertFalse(result.getMessage().contains("top-secret-value"));
    }
}
