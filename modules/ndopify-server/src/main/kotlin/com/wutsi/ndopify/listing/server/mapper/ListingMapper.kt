package com.wutsi.ndopify.listing.server.mapper

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingSectionSummary
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.domain.ListingImageEntity
import com.wutsi.ndopify.listing.server.image.ListingImages
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.platform.image.ImageService
import org.springframework.stereotype.Service

@Service
class ListingMapper(private val imageService: ImageService) {
    /**
     * The full listing. When [includeExactLocation] is false, `accessDirections` and the exact coordinates are left
     * out: only an admin or the listing's agent may read them. `landmark` is always public.
     */
    fun toListing(
        entity: ListingEntity,
        sections: List<ListingSectionSummary>,
        includeExactLocation: Boolean,
    ): Listing {
        return Listing(
            id = entity.id ?: -1,
            version = entity.version ?: 0,
            mandateId = entity.mandate.id ?: -1,
            agentId = entity.agent.id ?: -1,
            propertyCategory = entity.propertyCategory,
            listingType = entity.listingType,
            status = entity.status,
            underOffer = entity.mandate.status == MandateStatus.UNDER_OFFER,
            cityId = entity.cityId,
            neighborhoodId = entity.neighborhoodId,
            landmark = entity.landmark,
            accessDirections = entity.accessDirections.takeIf { includeExactLocation },
            longitude = entity.longitude.takeIf { includeExactLocation },
            latitude = entity.latitude.takeIf { includeExactLocation },
            propertyType = entity.propertyType,
            furnitureType = entity.furnitureType,
            rooms = entity.rooms,
            bathrooms = entity.bathrooms,
            livingRooms = entity.livingRooms,
            kitchens = entity.kitchens,
            parkings = entity.parkings,
            area = entity.area,
            levels = entity.levels,
            units = entity.units,
            floorLevel = entity.floorLevel,
            waterMeter = entity.waterMeter,
            dedicatedWaterMeter = entity.dedicatedWaterMeter,
            waterTank = entity.waterTank,
            waterWell = entity.waterWell,
            electricityMeter = entity.electricityMeter,
            dedicatedElectricityMeter = entity.dedicatedElectricityMeter,
            generatorSet = entity.generatorSet,
            solarPanel = entity.solarPanel,
            roadPaved = entity.roadPaved,
            trackAccessibleByCar = entity.trackAccessibleByCar,
            trackInaccessibleByCar = entity.trackInaccessibleByCar,
            securedFenced = entity.securedFenced,
            securityGuard = entity.securityGuard,
            videoSurveillance = entity.videoSurveillance,
            price = entity.price,
            currencyCode = entity.currencyCode,
            pricePeriodicityType = entity.pricePeriodicityType,
            securityDeposit = entity.securityDeposit,
            advanceRent = entity.advanceRent,
            leaseTerm = entity.leaseTerm,
            noticePeriod = entity.noticePeriod,
            availableFrom = entity.availableFrom,
            agentRemarks = entity.agentRemarks,
            sections = sections,
            title = entity.title,
            summary = entity.summary,
            description = entity.description,
            url = entity.url,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            publishedAt = entity.publishedAt,
            closedAt = entity.closedAt,
            errorCodes = entity.errorCodes,
            errorMessage = entity.errorMessage,
            retries = entity.retries,
            verifiedAt = entity.verifiedAt,
            ownershipVerified = entity.ownershipVerified,
            heroImageId = entity.heroImageId,
        )
    }

    fun toListingSummary(entity: ListingEntity): ListingSummary {
        return ListingSummary(
            id = entity.id ?: -1,
            mandateId = entity.mandate.id ?: -1,
            agentId = entity.agent.id ?: -1,
            propertyCategory = entity.propertyCategory,
            listingType = entity.listingType,
            status = entity.status,
            underOffer = entity.mandate.status == MandateStatus.UNDER_OFFER,
            cityId = entity.cityId,
            neighborhoodId = entity.neighborhoodId,
            propertyType = entity.propertyType,
            furnitureType = entity.furnitureType,
            rooms = entity.rooms,
            bathrooms = entity.bathrooms,
            area = entity.area,
            levels = entity.levels,
            units = entity.units,
            price = entity.price,
            currencyCode = entity.currencyCode,
            pricePeriodicityType = entity.pricePeriodicityType,
            availableFrom = entity.availableFrom,
            leaseTerm = entity.effectiveLeaseTerm(),
            title = entity.title,
            summary = entity.summary,
            url = entity.url,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            publishedAt = entity.publishedAt,
            closedAt = entity.closedAt,
            heroImageId = entity.heroImageId,
        )
    }

    fun toListingImage(entity: ListingImageEntity): ListingImage {
        return ListingImage(
            id = entity.id ?: -1,
            listingId = entity.listingId,
            url = entity.url,
            mimeType = entity.mimeType,
            status = entity.status,
            errorMessage = entity.errorMessage,
            title = entity.title,
            description = entity.description,
            width = entity.width,
            height = entity.height,
            quality = entity.quality,
            variants = ListingImages.variants(entity.url, entity.width, imageService),
            socialUrl = ListingImages.social(entity.url, imageService),
        )
    }
}
