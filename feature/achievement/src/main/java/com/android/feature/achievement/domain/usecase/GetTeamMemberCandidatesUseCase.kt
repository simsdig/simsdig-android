package com.android.feature.achievement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.repository.AchievementRepository

class GetTeamMemberCandidatesUseCase(
    private val achievementRepository: AchievementRepository
) {
    suspend operator fun invoke(search: String? = null): Resource<List<TeamMemberCandidate>> {
        return achievementRepository.getTeamMemberCandidates(search)
    }
}
