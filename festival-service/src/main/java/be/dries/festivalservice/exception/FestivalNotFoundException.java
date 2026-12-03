package be.dries.festivalservice.exception;

/**
 * Thrown when a festival id does not exist; mapped to HTTP 404 by the GlobalExceptionHandler.
 */
public class FestivalNotFoundException extends RuntimeException {

    public FestivalNotFoundException(Long id) {
        super("Festival with id " + id + " was not found");
    }
}
