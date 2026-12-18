
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.ReviewRequest;
import com.scaler.ecommerce.dto.ReviewResponse;
import com.scaler.ecommerce.entity.Product;
import com.scaler.ecommerce.entity.Review;
import com.scaler.ecommerce.entity.User;
import com.scaler.ecommerce.repository.ProductRepository;
import com.scaler.ecommerce.repository.ReviewRepository;
import com.scaler.ecommerce.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public ReviewService(
            ReviewRepository reviewRepository,
            ProductRepository productRepository,
            UserRepository userRepository) {

        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ReviewResponse addReview(
            ReviewRequest request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"));

        if (reviewRepository.existsByUserAndProduct(user, product)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You have already reviewed this product");
        }

        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(request.rating());
        review.setComment(request.comment());

        return convertToResponse(reviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getReviewsByProduct(Long productId) {

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"));

        return reviewRepository
                .findByProductOrderByCreatedAtDesc(product)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Transactional
    public ReviewResponse updateReview(
            Long reviewId,
            ReviewRequest request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        Review review = reviewRepository.findByIdAndUser(reviewId, user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Review not found or you are not allowed to update it"));

        if (!review.getProduct().getId().equals(request.productId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product ID cannot be changed for an existing review");
        }

        review.setRating(request.rating());
        review.setComment(request.comment());

        return convertToResponse(reviewRepository.save(review));
    }

    @Transactional
    public void deleteReview(
            Long reviewId,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        Review review = reviewRepository.findByIdAndUser(reviewId, user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Review not found or you are not allowed to delete it"));

        reviewRepository.delete(review);
    }

    private User getLoggedInUser(Authentication authentication) {

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }

    private ReviewResponse convertToResponse(Review review) {

        return new ReviewResponse(
                review.getId(),
                review.getProduct().getId(),
                review.getProduct().getName(),
                review.getUser().getId(),
                review.getUser().getName(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }
}
