package cern.rade.services.japc.timing;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Which BCDs to read: those of the whole machine, or of the SPS or LEI running alone.
 */
public enum BcdVariant {
    DEFAULT,
    SPS_ALONE,
    LEI_ALONE;

    /**
     * @param variant the {@code variant} query parameter, null for the default
     * @throws ResponseStatusException (400) if it is not {@code sps-alone} or {@code lei-alone}
     */
    public static BcdVariant of(String variant) {
        if (variant == null) {
            return DEFAULT;
        }
        return switch (variant) {
            case "sps-alone" -> SPS_ALONE;
            case "lei-alone" -> LEI_ALONE;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "variant must be sps-alone or lei-alone");
        };
    }
}
