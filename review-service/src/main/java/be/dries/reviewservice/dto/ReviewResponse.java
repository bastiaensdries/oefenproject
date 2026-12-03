package be.dries.reviewservice.dto;

/**
 * Outgoing payload for a review. It only exposes what a client needs; the storage details of
 * the document stay inside the service layer.
 */
public record ReviewResponse(
        String id,
        Long festivalId,
        String author,
        int rating,
        String comment
) {
}
