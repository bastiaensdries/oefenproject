package be.dries.reviewservice.controller;

import be.dries.reviewservice.dto.ReviewRequest;
import be.dries.reviewservice.dto.ReviewResponse;
import be.dries.reviewservice.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Thin HTTP layer: validates input, delegates to the service and wraps results in ResponseEntity.
 * It never talks to the repository directly. A festivalId without reviews yields 200 with an
 * empty list, not a 404: "no reviews yet" is a normal state.
 */
@RestController
@RequestMapping("/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService service;

    @GetMapping("/festival/{festivalId}")
    public ResponseEntity<List<ReviewResponse>> findByFestivalId(@PathVariable Long festivalId) {
        return ResponseEntity.ok(service.findByFestivalId(festivalId));
    }

    @PostMapping
    public ResponseEntity<ReviewResponse> create(@Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }
}
