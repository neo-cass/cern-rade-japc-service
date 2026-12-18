package cern.rade.services.japc.format;

import cern.japc.value.ParameterValue;
import cern.rade.services.codec.CodecException;
import cern.rade.services.codec.cbor.CBORCodec;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractHttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;

import java.io.IOException;

/**
 * Reads CBOR request bodies as JAPC values and writes {@link NamedValue} responses as CBOR.
 */
public class CBORConverter extends AbstractHttpMessageConverter<Object> {
    private final int maxBodyBytes;

    public CBORConverter(MediaType mediaType, int maxBodyBytes) {
        super(mediaType);
        this.maxBodyBytes = maxBodyBytes;
    }

    @Override
    protected boolean supports(Class<?> clazz) {
        return true;
    }

    @Override
    public boolean canRead(Class<?> clazz, MediaType mediaType) {
        return ParameterValue.class == clazz && canRead(mediaType);
    }

    @Override
    public boolean canWrite(Class<?> clazz, MediaType mediaType) {
        return NamedValue.class == clazz && canWrite(mediaType);
    }

    @Override
    protected Object readInternal(Class<?> clazz, HttpInputMessage inputMessage) throws IOException {
        try {
            return CBORCodec.decode(Format.readBody(inputMessage, maxBodyBytes));
        } catch (CodecException e) {
            throw new HttpMessageNotReadableException(e.getMessage(), e, inputMessage);
        }
    }

    @Override
    protected void writeInternal(Object object, HttpOutputMessage outputMessage) throws IOException {
        try {
            outputMessage.getBody().write(CBORCodec.encode(((NamedValue) object).value()));
        } catch (CodecException e) {
            throw new HttpMessageNotWritableException(e.getMessage(), e);
        }
    }
}
