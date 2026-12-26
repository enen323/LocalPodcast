package com.localpodcast.core.common.result;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class ResultTest {

    @Test
    public void successCarriesValue() {
        Result<String> result = Result.success("ok");

        assertTrue(result.isSuccess());
        assertFalse(result.isFailure());
        assertEquals("ok", result.getValue());
    }

    @Test
    public void failureCarriesError() {
        IllegalStateException cause = new IllegalStateException("boom");
        Result<String> result = Result.failure(cause);

        assertTrue(result.isFailure());
        assertFalse(result.isSuccess());
        assertSame(cause, result.getError());
    }

    @Test
    public void valueOnFailureThrows() {
        Result<String> result = Result.failure(new IllegalStateException("boom"));

        try {
            result.getValue();
            fail("expected IllegalStateException");
        } catch (IllegalStateException expected) {
            assertEquals("Result is a failure: boom", expected.getMessage());
        }
    }

    @Test
    public void errorOnSuccessThrows() {
        Result<String> result = Result.success("ok");

        try {
            result.getError();
            fail("expected IllegalStateException");
        } catch (IllegalStateException expected) {
            assertEquals("Result is a success", expected.getMessage());
        }
    }

    @Test
    public void nullErrorIsRejected() {
        try {
            Result.failure(null);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertEquals("error must not be null", expected.getMessage());
        }
    }
}
