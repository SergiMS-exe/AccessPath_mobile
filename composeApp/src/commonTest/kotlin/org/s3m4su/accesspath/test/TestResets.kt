package org.s3m4su.accesspath.test

import org.s3m4su.accesspath.data.api.AccountApi
import org.s3m4su.accesspath.data.api.ContributionApi
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FormApi
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.ProfileApi
import org.s3m4su.accesspath.data.api.SubmissionApi
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.reviews.MyReviewsStore

object TestResets {

    fun all() {
        AuthRepository.reset(FakeSettings())
        MyReviewsStore.reset(FakeSettings())
        PlaceApi.searchOverride = null
        PlaceApi.mapPinsOverride = null
        PlaceApi.mapPinsWithFiltersOverride = null
        PlaceApi.detailOverride = null
        PlaceApi.importFromCatalogOverride = null
        PlaceApi.resolveLinkOverride = null
        PlaceApi.createCommunityOverride = null
        PlaceApi.savedPlacesOverride = null
        PlaceApi.nearbyOverride = null
        PlaceApi.nearbyPageOverride = null
        PlaceApi.nearbyPageWithFiltersOverride = null
        ContributionApi.nextQuestionOverride = null
        ContributionApi.saveOverride = null
        ContributionApi.deleteOverride = null
        SubmissionApi.saveOverride = null
        ProfileApi.getOverride = null
        ProfileApi.setOverride = null
        ProfileApi.deleteOverride = null
        FormApi.dimensionsOverride = null
        FitApi.forPlaceOverride = null
        FitApi.forPlacesOverride = null
        FitApi.prioritiesOverride = null
        FitApi.setPriorityOverride = null
        FitApi.resetOverride = null
        AccountApi.deleteOverride = null
        AccountApi.exportOverride = null
        AccountApi.reportOverride = null
        AccountApi.blockOverride = null
        AccountApi.listBlocksOverride = null
        AccountApi.unblockOverride = null
    }
}
