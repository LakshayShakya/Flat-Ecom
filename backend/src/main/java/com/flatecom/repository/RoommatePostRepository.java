package com.flatecom.repository;

import com.flatecom.model.RoommatePost;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoommatePostRepository extends JpaRepository<RoommatePost, Long> {
    List<RoommatePost> findByCollegeIgnoreCaseOrderByCreatedAtDesc(String college);
    List<RoommatePost> findAllByOrderByCreatedAtDesc();
}
