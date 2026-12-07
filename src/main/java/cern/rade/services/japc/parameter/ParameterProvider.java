package cern.rade.services.japc.parameter;

import cern.japc.core.Parameter;
import cern.japc.core.ParameterException;
import cern.japc.core.factory.ParameterFactory;
import cern.japc.core.factory.ParameterFactoryConstants;

/**
 * Creates the JAPC parameters the services work on, so that they can be given another source than the JAPC factory.
 */
@FunctionalInterface
public interface ParameterProvider {
    /**
     * @param parameterName the full name of the parameter, see {@link ParameterAddress#parameterName}
     * @return the parameter
     * @throws ParameterException if the parameter cannot be created
     */
    Parameter newParameter(String parameterName) throws ParameterException;

    /**
     * @return a provider that creates the parameters with the JAPC parameter factory
     */
    static ParameterProvider japc() {
        // JAPC reads both when the factory is first used: wildcard selectors in subscriptions; CCDB value
        // descriptors, without which RDA3 enums arrive as plain integers.
        System.getProperties().putIfAbsent(ParameterFactoryConstants.SYSPROP_DEFAULT_WILDCARD_SUBSCRIPTION_ON, "true");
        System.getProperties().putIfAbsent(ParameterFactoryConstants.SYSPROP_JAPC_CCS_DESCRIPTORS_ENABLED, "true");
        return name -> ParameterFactory.get().newParameter(name);
    }
}
