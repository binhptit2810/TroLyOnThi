package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class CommunityService {
    private final CommunityQuizRepository sets;
    private final QuizRepository quizzes;
    private final CohortQuestionRepository questions;

    CommunityService(CommunityQuizRepository sets, QuizRepository quizzes, CohortQuestionRepository questions) {
        this.sets = sets;
        this.quizzes = quizzes;
        this.questions = questions;
    }

    @Transactional
    public CommunityDto.Submission share(Long user, CommunityDto.Share data) {
        var source = quizzes.lockPersonal(data.quizId(), user)
                .orElseThrow(() -> new ResourceNotFoundException("QUIZ_NOT_FOUND", "Không tìm thấy đề cá nhân của bạn."));
        if (sets.existsBySourceQuizId(data.quizId())) {
            throw new ConflictException("ALREADY_SHARED", "Bạn đã gửi đề này. Hãy xem mục Đề đã gửi.");
        }
        // Only the latest submitted revision waits for review. The live edition stays readable.
        sets.findByOriginalIdAndStatusInOrderById(source.originalId(), List.of("PENDING", "NEEDS_REVISION"))
                .forEach(this::hide);
        var set = sets.saveAndFlush(new CommunityQuiz(user, source.summary(), source.originalId()));
        for (var q : source.detail().questions()) {
            questions.save(CohortQuestion.shared(set.id(), user, set.title(), q));
        }
        return set.receipt(null);
    }

    private Map<Long, List<QuizDto.Question>> contents(List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return questions.findByCommunityIdInAndCohortIdIsNullOrderById(ids).stream()
                .collect(Collectors.groupingBy(CohortQuestion::communityId,
                        Collectors.mapping(CohortQuestion::snapshot, Collectors.toList())));
    }

    public List<CommunityDto.Submission> mine(Long user) {
        var mine = sets.findByOwnerIdOrderByIdDesc(user);
        var editable = contents(mine.stream().filter(s -> s.is("NEEDS_REVISION")).map(CommunityQuiz::id).toList());
        return mine.stream().map(set -> set.receipt(editable.get(set.id()))).toList();
    }

    @Transactional
    public CommunityDto.Submission revise(Long user, Long id, CommunityDto.Revision data) {
        var set = sets.findLockedById(id).filter(s -> s.ownedBy(user)).orElseThrow(this::notFound);
        if (!set.is("NEEDS_REVISION") || data.revision() != set.revision()) throw changed();
        var original = questions.findByCommunityIdInAndCohortIdIsNullOrderById(List.of(id));
        var revised = PersonalQuizService.validate(data.draft(), original.stream().map(CohortQuestion::snapshot).toList());
        if (original.size() != revised.size() || QuizService.clean(data.title()).isBlank()) {
            throw new BadRequestException("INVALID_REVISION", "Kiểm tra tên đề và số câu hỏi.");
        }
        set.resubmit(data.title().strip());
        for (int i = 0; i < original.size(); i++) {
            var q = revised.get(i);
            var item = original.get(i);
            if (!item.snapshot().quote().equals(q.quote())) {
                throw new BadRequestException("INVALID_QUOTE", "Cần giữ nguyên trích dẫn đã xác minh.");
            }
            item.resubmit(set.title(), q);
        }
        return set.receipt(null);
    }

    public CommunityDto.Catalogue catalogue(String search, int page) {
        var result = sets.published(search.strip(), BankModerationService.page(page));
        return new CommunityDto.Catalogue(result.getContent(), result.getTotalElements(), result.getTotalPages());
    }

    public List<QuizDto.Question> preview(Long id) {
        var set = sets.findById(id).filter(s -> s.is("PUBLISHED")).orElseThrow(this::notFound);
        return published(set.id()).stream().map(CohortQuestion::snapshot).toList();
    }

    private List<CohortQuestion> published(Long id) {
        var items = questions.findByCommunityIdAndCohortIdIsNullAndStatusOrderById(id, "PUBLISHED");
        if (items.isEmpty()) throw notFound();
        return items;
    }

    @Transactional
    public QuizDto.Summary open(Long user, Long id) {
        var set = sets.findLockedById(id).filter(s -> s.is("PUBLISHED")).orElseThrow(this::notFound);
        var items = published(id);
        String key = String.join("-", items.stream().map(CohortQuestion::key).toList());
        return quizzes.findByOwnerIdAndBankCohortIdAndBankSetKey(user, null, key)
                .orElseGet(() -> quizzes.saveAndFlush(PersonalQuiz.forCommunity(user, set.title(), key,
                        items.stream().map(CohortQuestion::snapshot).toList()))).summary();
    }

    ModerationDto.Queue reviewQueue(String status, String search, Pageable page) {
        var result = sets.findByStatusAndTitleContainingIgnoreCaseOrderBySubmittedAtAscIdAsc(status, search, page);
        var data = contents(result.stream().map(CommunityQuiz::id).toList());
        return new ModerationDto.Queue(result.stream().map(set -> set.moderation(data.get(set.id()))).toList(),
                result.getTotalElements(), result.getTotalPages());
    }

    void review(Long admin, Long id, int revision, String feedback) {
        var set = sets.findLockedById(id).orElseThrow(this::notFound);
        if (!set.is("PENDING") || revision != set.revision()) throw changed();
        var items = questions.findByCommunityIdInAndCohortIdIsNullOrderById(List.of(id));
        if (items.isEmpty() || items.stream().anyMatch(q -> !q.inState("PENDING"))) throw changed();
        if (feedback == null && set.originalId() != null) {
            sets.findByOriginalIdAndStatusInOrderById(set.originalId(), List.of("PUBLISHED"))
                    .forEach(this::hide);
        }
        set.review(admin, feedback);
        items.forEach(q -> q.review(admin, feedback));
    }

    @Transactional
    public void withdraw(Long user, Long id) {
        var set = sets.findLockedById(id).filter(s -> s.ownedBy(user)).orElseThrow(this::notFound);
        if (!set.is("HIDDEN")) hide(set);
    }

    private void hide(CommunityQuiz set) {
        set.hide();
        questions.findByCommunityIdInAndCohortIdIsNullOrderById(List.of(set.id()))
                .forEach(CohortQuestion::hide);
    }

    private ConflictException changed() {
        return new ConflictException("SET_CHANGED", "Đề đã thay đổi. Hãy tải lại danh sách.");
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("COMMUNITY_NOT_FOUND", "Không tìm thấy đề cộng đồng.");
    }
}
