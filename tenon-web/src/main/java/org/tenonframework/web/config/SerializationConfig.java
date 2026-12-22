package org.tenonframework.web.config;

/**
 * Configuration for JSON serialization under the {@code web.serialization} section.
 *
 * <p>The defaults format dates as {@code yyyy-MM-dd HH:mm:ss} in {@code GMT+8}, keep numbers and
 * booleans in their native JSON types, omit {@code null} bean properties, and serialize enums as
 * ordinals. Setting any {@code nullXxxAsYyy} switch also makes all bean {@code null} properties
 * writable, matching the behavior of the source configuration format.</p>
 *
 * @author Tang
 */
public final class SerializationConfig {

    /** Default date pattern used for {@code Date} and {@code LocalDateTime}. */
    public static final String DEFAULT_DATE_FORMAT = "yyyy-MM-dd HH:mm:ss";

    /** Default time zone used for date formatting. */
    public static final String DEFAULT_TIME_ZONE = "GMT+8";

    private String dateFormat = DEFAULT_DATE_FORMAT;
    private String timeZone = DEFAULT_TIME_ZONE;
    private boolean dateAsMillisecond;
    private boolean longAsString;
    private boolean boolAsInt;
    private boolean nullStringAsEmpty;
    private boolean nullBoolAsFalse;
    private boolean nullNumberAsZero;
    private boolean nullArrayAsEmpty;
    private boolean nullAsWriteable;
    private boolean enumAsName;

    /**
     * Returns the date pattern. An empty value disables pattern-based date formatting.
     * @return the date pattern
     */
    public String getDateFormat() {
        return dateFormat;
    }

    /**
     * Sets the date pattern. Blank values are ignored.
     * @param dateFormat the date pattern
     */
    public void setDateFormat(String dateFormat) {
        if (dateFormat != null && !dateFormat.trim().isEmpty()) {
            this.dateFormat = dateFormat.trim();
        }
    }

    /**
     * Returns the time zone id.
     * @return the time zone id
     */
    public String getTimeZone() {
        return timeZone;
    }

    /**
     * Sets the time zone id. Blank values are ignored.
     * @param timeZone the time zone id
     */
    public void setTimeZone(String timeZone) {
        if (timeZone != null && !timeZone.trim().isEmpty()) {
            this.timeZone = timeZone.trim();
        }
    }

    /**
     * Returns whether dates are written as epoch milliseconds instead of formatted text.
     * @return {@code true} for epoch milliseconds
     */
    public boolean isDateAsMillisecond() {
        return dateAsMillisecond;
    }

    /**
     * Sets whether dates are written as epoch milliseconds.
     * @param dateAsMillisecond the flag
     */
    public void setDateAsMillisecond(boolean dateAsMillisecond) {
        this.dateAsMillisecond = dateAsMillisecond;
    }

    /**
     * Returns whether {@code long} values are written as JSON strings.
     * @return {@code true} for string values
     */
    public boolean isLongAsString() {
        return longAsString;
    }

    /**
     * Sets whether {@code long} values are written as JSON strings.
     * @param longAsString the flag
     */
    public void setLongAsString(boolean longAsString) {
        this.longAsString = longAsString;
    }

    /**
     * Returns whether booleans are written as {@code 1} and {@code 0}.
     * @return {@code true} for numeric booleans
     */
    public boolean isBoolAsInt() {
        return boolAsInt;
    }

    /**
     * Sets whether booleans are written as {@code 1} and {@code 0}.
     * @param boolAsInt the flag
     */
    public void setBoolAsInt(boolean boolAsInt) {
        this.boolAsInt = boolAsInt;
    }

    /**
     * Returns whether {@code null} strings are written as empty strings.
     * @return {@code true} for empty strings
     */
    public boolean isNullStringAsEmpty() {
        return nullStringAsEmpty;
    }

    /**
     * Sets whether {@code null} strings are written as empty strings.
     * @param nullStringAsEmpty the flag
     */
    public void setNullStringAsEmpty(boolean nullStringAsEmpty) {
        this.nullStringAsEmpty = nullStringAsEmpty;
    }

    /**
     * Returns whether {@code null} booleans are written as {@code false}.
     * @return {@code true} for {@code false}
     */
    public boolean isNullBoolAsFalse() {
        return nullBoolAsFalse;
    }

    /**
     * Sets whether {@code null} booleans are written as {@code false}.
     * @param nullBoolAsFalse the flag
     */
    public void setNullBoolAsFalse(boolean nullBoolAsFalse) {
        this.nullBoolAsFalse = nullBoolAsFalse;
    }

    /**
     * Returns whether {@code null} numbers are written as {@code 0}.
     * @return {@code true} for zero
     */
    public boolean isNullNumberAsZero() {
        return nullNumberAsZero;
    }

    /**
     * Sets whether {@code null} numbers are written as {@code 0}.
     * @param nullNumberAsZero the flag
     */
    public void setNullNumberAsZero(boolean nullNumberAsZero) {
        this.nullNumberAsZero = nullNumberAsZero;
    }

    /**
     * Returns whether {@code null} arrays and collections are written as empty arrays.
     * @return {@code true} for empty arrays
     */
    public boolean isNullArrayAsEmpty() {
        return nullArrayAsEmpty;
    }

    /**
     * Sets whether {@code null} arrays and collections are written as empty arrays.
     * @param nullArrayAsEmpty the flag
     */
    public void setNullArrayAsEmpty(boolean nullArrayAsEmpty) {
        this.nullArrayAsEmpty = nullArrayAsEmpty;
    }

    /**
     * Returns whether all {@code null} bean properties are written.
     * @return {@code true} when null properties are kept
     */
    public boolean isNullAsWriteable() {
        return nullAsWriteable;
    }

    /**
     * Sets whether all {@code null} bean properties are written.
     * @param nullAsWriteable the flag
     */
    public void setNullAsWriteable(boolean nullAsWriteable) {
        this.nullAsWriteable = nullAsWriteable;
    }

    /**
     * Returns whether enums are written by name instead of ordinal.
     * @return {@code true} for enum names
     */
    public boolean isEnumAsName() {
        return enumAsName;
    }

    /**
     * Sets whether enums are written by name instead of ordinal.
     * @param enumAsName the flag
     */
    public void setEnumAsName(boolean enumAsName) {
        this.enumAsName = enumAsName;
    }

    /**
     * Returns whether any typed null replacement is enabled.
     *
     * <p>Enabling one of these switches implicitly makes all bean null properties writable.</p>
     * @return {@code true} when a typed null replacement is configured
     */
    public boolean hasNullReplacement() {
        return nullStringAsEmpty || nullBoolAsFalse || nullNumberAsZero || nullArrayAsEmpty;
    }

    /**
     * Returns whether bean null properties must be written at all.
     * @return {@code true} when nulls are explicitly or implicitly writable
     */
    public boolean isWriteNulls() {
        return nullAsWriteable || hasNullReplacement();
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "SerializationConfig{dateFormat='" + dateFormat + "', timeZone='" + timeZone
                + "', dateAsMillisecond=" + dateAsMillisecond + ", longAsString=" + longAsString
                + ", boolAsInt=" + boolAsInt + ", nullStringAsEmpty=" + nullStringAsEmpty
                + ", nullBoolAsFalse=" + nullBoolAsFalse + ", nullNumberAsZero=" + nullNumberAsZero
                + ", nullArrayAsEmpty=" + nullArrayAsEmpty + ", nullAsWriteable=" + nullAsWriteable
                + ", enumAsName=" + enumAsName + '}';
    }
}
