package be.dries.reviewservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document for a review. It stays inside the service layer: the controller only sees DTOs.
 * The id is a String because MongoDB stores ObjectId values; Spring Data converts them for us.
 */
@Document(collection = "reviews")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Review {

    @Id
    private String id;

    private Long festivalId;

    private String author;

    private int rating;

    private String comment;
}
