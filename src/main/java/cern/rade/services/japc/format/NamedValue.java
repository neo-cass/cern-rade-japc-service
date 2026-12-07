package cern.rade.services.japc.format;

import cern.japc.value.ParameterValue;
import cern.japc.value.ValueDescriptor;

import java.util.function.Supplier;

/**
 * A value to send together with the name of its property or field, which the LabVIEW format needs to label the type
 * descriptor it derives, and the JAPC descriptor of the parameter, which it needs for an empty enum array.
 *
 * @param valueDescriptor the descriptor of the property if the value is a map, otherwise the one of the field
 */
public record NamedValue(String name, ParameterValue value, Supplier<ValueDescriptor> valueDescriptor) {
}
