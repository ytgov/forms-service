package ca.yukon.aem.core.models;

import com.adobe.aemds.guide.common.GuideFileUpload;

/**
 * Bean for the File Attachment (Custom) component. Besides the file name pattern, it gives the
 * widget its authorable messages. A blank message is left blank here: the widget fills in the default
 * in the language of the page it is shown on. It isn't chosen here because AEM caches the form's HTML
 * without regard to the page the form is embedded in.
 *
 * <p>Message placeholders: {@code {fileName}}, {@code {size}}, {@code {maxSize}}, {@code {maxTotal}}
 * and, in the total row, {@code {total}}. A placeholder without a value is left out.</p>
 */
public class CustomGuideFileUpload extends GuideFileUpload {

    /** The component's resource type, as stored on its fields. */
    public static final String RESOURCE_TYPE = "yukon-forms/components/adaptiveForm/customfileupload";
    /** Property holding the Maximum total size in MB. */
    public static final String MAX_TOTAL_SIZE = "maxTotalSize";

    public CustomGuideFileUpload() {
    }

    public String getFileNamePattern() {
        return this.resourceProps.get("fileNamePattern", String.class);
    }

    /** The "File name not allowed" message as authored; blank when the default applies. */
    public String getFileNamePatternMessage() {
        return this.resourceProps.get("fileNamePatternMessage", String.class);
    }

    public String getShowAlertMessage() {
        Boolean value = this.resourceProps.get("showAlertMessage", Boolean.class);
        return value != null && value ? "true" : "false";
    }

    public String getMsgFileTooLarge() {
        return message("msgFileTooLarge");
    }

    public String getMsgFileNameNotAllowed() {
        return message("fileNamePatternMessage");
    }

    /** "Duplicate file": a file with the same name as an attached one (ignoring case) isn't added. */
    public String getMsgDuplicateFile() {
        return message("msgDuplicateFile");
    }

    /** "Total too large": used only when a Maximum total size is set. */
    public String getMsgTotalTooLarge() {
        return message("msgTotalTooLarge");
    }

    /**
     * The Maximum total size in MB (binary, as AEM's Maximum file size), as a plain number such as
     * "20" or "12.5". Blank when it isn't set or isn't a positive number: the total is then not checked.
     */
    public String getMaxTotalSize() {
        java.math.BigDecimal mb = maxTotalSizeMb(this.resourceProps.get(MAX_TOTAL_SIZE));
        return mb == null ? "" : mb.toPlainString();
    }

    /**
     * A Maximum total size property value in MB, or {@code null} when it isn't set or isn't a positive
     * number. Shared with the server-side check on submit, so both read the setting the same way.
     */
    public static java.math.BigDecimal maxTotalSizeMb(Object value) {
        if (value == null) {
            return null;
        }
        try {
            double mb = Double.parseDouble(value.toString().trim());
            if (!(mb > 0) || Double.isInfinite(mb)) {
                return null;
            }
            return java.math.BigDecimal.valueOf(mb).stripTrailingZeros();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String getMsgTotal() {
        return message("msgTotal");
    }

    /** An authored message, trimmed, or "" when it's blank: the widget then uses its default in the page's language. */
    private String message(String property) {
        String value = this.resourceProps.get(property, String.class);
        return value == null ? "" : value.trim();
    }
}
