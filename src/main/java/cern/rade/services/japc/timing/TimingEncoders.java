package cern.rade.services.japc.timing;

import cern.rade.services.japc.format.Format;
import cern.rade.services.japc.format.Formats;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.HttpMediaTypeNotAcceptableException;

import java.util.List;

/**
 * The timing encoders, one per format that the timing API offers. Adding an encoder to the application context offers
 * its format.
 */
@Component
public class TimingEncoders {
    private final List<TimingEncoder> encoders;

    public TimingEncoders(List<TimingEncoder> encoders) {
        this.encoders = encoders;
    }

    /**
     * @return the encoder of the format, or null if the timing API does not offer it
     */
    public TimingEncoder forFormat(Format format) {
        return encoders.stream().filter(encoder -> encoder.format().subprotocol().equals(format.subprotocol())).findFirst().orElse(null);
    }

    /**
     * @return the encoder of the format the request asks for
     * @throws HttpMediaTypeNotAcceptableException (406) if the timing API does not offer that format or {@code Accept} allows none
     */
    public TimingEncoder negotiate(HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        Format format = Formats.negotiate(request);
        TimingEncoder encoder = forFormat(format);
        if (encoder == null || !Formats.accepts(request, format)) {
            throw new HttpMediaTypeNotAcceptableException(mediaTypes());
        }
        return encoder;
    }

    private List<MediaType> mediaTypes() {
        return encoders.stream().map(encoder -> encoder.format().mediaType()).toList();
    }
}
