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
        // Wraps every parameter so that subscriptions accept wildcard selectors; JAPC reads it when the factory is first used.
        System.getProperties().putIfAbsent(ParameterFactoryConstants.SYSPROP_DEFAULT_WILDCARD_SUBSCRIPTION_ON, "true");
        return name -> ParameterFactory.get().newParameter(name);
    }
}
