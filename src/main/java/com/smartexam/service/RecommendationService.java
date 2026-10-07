package com.smartexam.service;

import com.smartexam.dao.AttemptDao;
import com.smartexam.model.LearningProgress;
import com.smartexam.model.StudentProfile;
import java.util.Comparator;
import java.util.List;

public final class RecommendationService {
    private final AttemptDao attempts;public RecommendationService(AttemptDao attempts){this.attempts=attempts;}
    public StudentProfile profile(long studentId){return new StudentProfile(studentId,attempts.progress(studentId));}
    public List<LearningProgress> weakest(long studentId,int limit){return attempts.progress(studentId).stream().filter(p->p.possible()>0).sorted(Comparator.comparingDouble(LearningProgress::mastery)).limit(limit).toList();}
}
