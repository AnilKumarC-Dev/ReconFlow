package io.reconflow.jackson;

import java.lang.reflect.Type;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import org.hibernate.type.format.AbstractJsonFormatMapper;

public class ReconFlowJsonFormatMapper extends AbstractJsonFormatMapper {

    private final ObjectMapper objectMapper;

    public ReconFlowJsonFormatMapper() {
        this.objectMapper = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .build();
    }

    @Override
    protected <T> T fromString(CharSequence value, Type javaType) {
        try {
            return objectMapper.readValue(
                    value.toString(),
                    objectMapper.constructType(javaType));
        } catch (Exception exception) {
            throw new IllegalArgumentException("Could not deserialize JSON value", exception);
        }
    }

    @Override
    protected <T> String toString(T value, Type javaType) {
        try {
            return objectMapper.writerFor(objectMapper.constructType(javaType))
                    .writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Could not serialize JSON value", exception);
        }
    }
}
