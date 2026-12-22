package com.example.web;

import org.tenonframework.web.mark.Controller;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * Test-only controller exposing a payload that exercises JSON serialization settings.
 *
 * @author Tang
 */
@Controller
@Path("/serialization")
public class SerializationController {

    /**
     * Returns a payload with dates, numbers, booleans, enums and null values.
     * @return the payload
     */
    @GET
    @Path("/payload")
    public Payload payload() {
        return new Payload();
    }

    /**
     * Payload whose field types cover all serialization switches.
     */
    public static final class Payload {
        private final Date date = Date.from(Instant.parse("2026-12-22T02:03:04Z"));
        private final LocalDateTime localDateTime = LocalDateTime.of(2026, 12, 22, 10, 3, 4);
        private final long id = 9007199254740993L;
        private final boolean active = true;
        private final Status status = Status.ACTIVE;
        private final String missingString = null;
        private final Boolean missingBool = null;
        private final Integer missingNumber = null;
        private final List<String> missingList = null;

        /**
         * Returns the date.
         * @return the date
         */
        public Date getDate() {
            return date;
        }

        /**
         * Returns the local date time.
         * @return the local date time
         */
        public LocalDateTime getLocalDateTime() {
            return localDateTime;
        }

        /**
         * Returns the id.
         * @return the id
         */
        public long getId() {
            return id;
        }

        /**
         * Returns whether the payload is active.
         * @return the active flag
         */
        public boolean isActive() {
            return active;
        }

        /**
         * Returns the status.
         * @return the status
         */
        public Status getStatus() {
            return status;
        }

        /**
         * Returns the missing string.
         * @return the missing string
         */
        public String getMissingString() {
            return missingString;
        }

        /**
         * Returns the missing boolean.
         * @return the missing boolean
         */
        public Boolean getMissingBool() {
            return missingBool;
        }

        /**
         * Returns the missing number.
         * @return the missing number
         */
        public Integer getMissingNumber() {
            return missingNumber;
        }

        /**
         * Returns the missing list.
         * @return the missing list
         */
        public List<String> getMissingList() {
            return missingList;
        }
    }

    /**
     * Enum used to verify enum name and ordinal settings.
     */
    public enum Status {
        /** Active status. */
        ACTIVE,
        /** Inactive status. */
        INACTIVE
    }
}
