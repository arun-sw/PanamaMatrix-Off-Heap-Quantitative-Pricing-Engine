
package com.panama.exception;

/**
 * Custom exception thrown when a requested resource
 * cannot be found in the application.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(
            String resourceName,
            String fieldName,
            Object fieldValue) {

        super(String.format(
                "%s not found with %s : '%s'",
                resourceName,
                fieldName,
                fieldValue
        ));
    }
}
