package com.cohortprep.trolyonthi.cohorts;

import com.cohortprep.trolyonthi.cohorts.dto.CohortSummaryResponse;
import com.cohortprep.trolyonthi.cohorts.dto.CreateCohortRequest;
import com.cohortprep.trolyonthi.cohorts.dto.JoinCohortRequest;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserService;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CohortService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CohortRepository cohortRepository;
    private final CohortMemberRepository cohortMemberRepository;
    private final UserService userService;

    public CohortService(
            CohortRepository cohortRepository,
            CohortMemberRepository cohortMemberRepository,
            UserService userService
    ) {
        this.cohortRepository = cohortRepository;
        this.cohortMemberRepository = cohortMemberRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<CohortSummaryResponse> listMyCohorts(Long userId) {
        List<CohortMember> memberships = cohortMemberRepository.findAllByUserIdWithCohortAndOwner(userId);
        if (memberships.isEmpty()) {
            return List.of();
        }
        List<Long> cohortIds = memberships.stream()
                .map(m -> m.getCohort().getId())
                .toList();
        Map<Long, Long> memberCounts = new HashMap<>();
        for (Object[] row : cohortMemberRepository.countGroupedByCohortIds(cohortIds)) {
            memberCounts.put((Long) row[0], (Long) row[1]);
        }
        return memberships.stream()
                .map(m -> CohortSummaryResponse.from(m, memberCounts.getOrDefault(m.getCohort().getId(), 1L)))
                .toList();
    }

    @Transactional
    public CohortSummaryResponse createCohort(Long userId, CreateCohortRequest request) {
        User owner = userService.getById(userId);
        String joinCode = generateUniqueJoinCode();
        Cohort cohort = cohortRepository.saveAndFlush(
                new Cohort(owner, request.name(), request.subjectName(), joinCode)
        );
        CohortMember ownerMembership = cohortMemberRepository.saveAndFlush(
                new CohortMember(cohort, owner, CohortMemberRole.OWNER)
        );
        return CohortSummaryResponse.from(ownerMembership, 1L);
    }

    @Transactional
    public CohortSummaryResponse joinCohort(Long userId, JoinCohortRequest request) {
        Cohort cohort = cohortRepository.findByJoinCode(request.joinCode())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "COHORT_NOT_FOUND",
                        "Không tìm thấy lớp học phần với mã mời \"" + request.joinCode() + "\"."
                ));

        if (cohortMemberRepository.existsByCohortIdAndUserId(cohort.getId(), userId)) {
            throw new ConflictException(
                    "ALREADY_COHORT_MEMBER",
                    "Bạn đã là thành viên của lớp học phần \"" + cohort.getName() + "\"."
            );
        }

        User user = userService.getById(userId);
        try {
            CohortMember membership = cohortMemberRepository.saveAndFlush(
                    new CohortMember(cohort, user, CohortMemberRole.MEMBER)
            );
            long count = cohortMemberRepository.countByCohortId(cohort.getId());
            return CohortSummaryResponse.from(membership, count);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(
                    "ALREADY_COHORT_MEMBER",
                    "Bạn đã tham gia lớp học phần này rồi."
            );
        }
    }

    @Transactional
    public void leaveCohort(Long userId, Long cohortId) {
        CohortMember membership = cohortMemberRepository.findLockedByCohortIdAndUserId(cohortId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "COHORT_MEMBERSHIP_NOT_FOUND",
                        "Bạn chưa tham gia lớp học phần này."
                ));
        if (membership.getMemberRole() == CohortMemberRole.OWNER) {
            throw new ConflictException(
                    "OWNER_CANNOT_LEAVE",
                    "Quản trị lớp không thể rời lớp. Bạn có thể xóa lớp nếu không còn sử dụng."
            );
        }
        cohortMemberRepository.delete(membership);
        cohortMemberRepository.flush();
    }

    @Transactional
    public void deleteCohort(Long userId, Long cohortId) {
        Cohort cohort = cohortRepository.findById(cohortId)
                .orElseThrow(() -> new ResourceNotFoundException("COHORT_NOT_FOUND", "Không tìm thấy lớp học phần."));
        if (!cohort.getOwner().getId().equals(userId)) {
            throw new ForbiddenException("COHORT_ACCESS_DENIED", "Chỉ người tạo lớp mới có quyền xóa lớp học phần này.");
        }
        cohortMemberRepository.deleteAllByCohortId(cohort.getId());
        cohortRepository.delete(cohort);
        cohortRepository.flush();
    }

    private String generateUniqueJoinCode() {
        for (int attempt = 0; attempt < 15; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!cohortRepository.existsByJoinCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique cohort join code");
    }
}
