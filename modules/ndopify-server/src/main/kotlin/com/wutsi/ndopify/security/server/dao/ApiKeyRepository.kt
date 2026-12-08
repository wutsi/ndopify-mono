package com.wutsi.ndopify.security.server.dao

import com.wutsi.ndopify.security.server.domain.ApiKeyEntity
import com.wutsi.ndopify.security.server.domain.UserEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

// ApiKeyEntity is @TenantId-filtered: every lookup only sees the current tenant's keys.
@Repository
interface ApiKeyRepository : CrudRepository<ApiKeyEntity, Long> {
    fun findByUserOrderByCreatedAtDesc(user: UserEntity): List<ApiKeyEntity>
    fun findBySecretHash(secretHash: String): ApiKeyEntity?
}
