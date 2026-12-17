package com.flatecom.service;

import com.flatecom.dto.Dtos.RoommateRequest;
import com.flatecom.dto.Dtos.RoommateResponse;
import com.flatecom.model.RoommatePost;
import com.flatecom.repository.RoommatePostRepository;
import com.flatecom.util.GlobalExceptionHandler.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RoommateService {

    private final RoommatePostRepository repository;

    public RoommateService(RoommatePostRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public RoommateResponse create(RoommateRequest req, Long userId) {
        RoommatePost post = RoommatePost.builder()
                .userId(userId)
                .title(req.title())
                .description(req.description())
                .college(req.college())
                .location(req.location())
                .budget(req.budget())
                .roommatesNeeded(req.roommatesNeeded() == null ? 1 : req.roommatesNeeded())
                .contactPhone(req.contactPhone())
                .build();
        return toDto(repository.save(post));
    }

    public List<RoommateResponse> list(String college) {
        List<RoommatePost> posts = (college == null || college.isBlank())
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByCollegeIgnoreCaseOrderByCreatedAtDesc(college);
        return posts.stream().map(this::toDto).toList();
    }

    @Transactional
    public void delete(Long id, Long userId) {
        RoommatePost p = repository.findById(id).orElseThrow(() ->
                new ApiException("Post not found", HttpStatus.NOT_FOUND));
        if (!p.getUserId().equals(userId)) {
            throw new ApiException("You can only delete your own posts.", HttpStatus.FORBIDDEN);
        }
        repository.delete(p);
    }

    public long count() { return repository.count(); }

    private RoommateResponse toDto(RoommatePost p) {
        return new RoommateResponse(p.getId(), p.getUserId(), p.getTitle(), p.getDescription(),
                p.getCollege(), p.getLocation(), p.getBudget(), p.getRoommatesNeeded(),
                p.getContactPhone(), p.getCreatedAt());
    }
}
