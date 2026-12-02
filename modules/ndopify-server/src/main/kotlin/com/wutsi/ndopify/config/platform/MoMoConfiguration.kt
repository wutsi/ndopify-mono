package com.wutsi.ndopify.config.platform

import com.wutsi.ndopify.platform.momo.MoMoGatewayProvider
import com.wutsi.ndopify.platform.momo.mtn.MoMoGatewayMtn
import com.wutsi.ndopify.platform.momo.mtn.MtnCollectionProduct
import com.wutsi.ndopify.platform.momo.mtn.MtnProductHealthIndicator
import com.wutsi.ndopify.platform.momo.mtn.MtnUserProvider
import com.wutsi.ndopify.platform.momo.mtn.impl.MtnUserProviderProduction
import com.wutsi.ndopify.platform.momo.mtn.impl.MtnUserProviderSandbox
import com.wutsi.ndopify.platform.momo.mtn.model.MtnEnvironment
import com.wutsi.ndopify.platform.momo.orange.MoMoGatewayOrange
import com.wutsi.ndopify.platform.util.http.Http
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.http.client.HttpClientSettings
import org.springframework.boot.http.client.JdkHttpClientBuilder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.json.JsonMapper
import java.net.http.HttpClient

@Configuration
class MoMoConfiguration(
    @param:Value("\${ndopify.mobile-money.mtn.environment}") private val environment: String,
    @param:Value("\${ndopify.mobile-money.mtn.callback-url}") private val callbackUrl: String,
    @param:Value("\${ndopify.mobile-money.mtn.collection.user-id}") private val collectionUserId: String,
    @param:Value("\${ndopify.mobile-money.mtn.collection.api-key}") private val collectionApiKey: String,
    @param:Value("\${ndopify.mobile-money.mtn.collection.subscription-key}") private val collectionSubscriptionKey: String,

    private val objectMapper: JsonMapper,
    private val httpClientSettings: HttpClientSettings,
) {
    @Bean
    fun moMoGatewayProvider(): MoMoGatewayProvider {
        return MoMoGatewayProvider(
            mtn = moMoGatewayMtn(),
            orange = moMoGatewayOrange()
        )
    }

    @Bean
    fun moMoGatewayOrange(): MoMoGatewayOrange {
        return MoMoGatewayOrange()
    }

    @Bean
    fun moMoGatewayMtn(): MoMoGatewayMtn {
        return MoMoGatewayMtn(collection = mtnCollectionProduct())
    }

    @Bean
    fun mtnCollectionHealthIndicator(): MtnProductHealthIndicator {
        return MtnProductHealthIndicator(
            environment = environment,
            product = mtnCollectionProduct()
        )
    }

    @Bean
    fun mtnCollectionProduct(): MtnCollectionProduct {
        val env = getMTNEnvironment()
        val http = Http(
            // The JDK client has no read timeout of its own: Http sets it on each request
            client = JdkHttpClientBuilder()
                .withCustomizer { builder -> builder.version(HttpClient.Version.HTTP_1_1) }
                .build(httpClientSettings.withReadTimeout(null)),
            objectMapper = objectMapper,
            readTimeout = httpClientSettings.readTimeout(),
        )
        return MtnCollectionProduct(
            environment = env,
            subscriptionKey = collectionSubscriptionKey,
            callbackUrl = callbackUrl,
            userProvider = createUserProvider(env, collectionUserId, collectionApiKey, collectionSubscriptionKey, http),
            http = http
        )
    }

    private fun createUserProvider(
        env: MtnEnvironment,
        userId: String,
        apiKey: String,
        subscriptionKey: String,
        http: Http
    ): MtnUserProvider {
        return if (env == MtnEnvironment.PRODUCTION) {
            MtnUserProviderProduction(userId, apiKey)
        } else {
            MtnUserProviderSandbox(subscriptionKey, callbackUrl, http)
        }
    }

    private fun getMTNEnvironment(): MtnEnvironment {
        return if (environment.equals("sandbox", ignoreCase = true)) {
            MtnEnvironment.SANDBOX
        } else {
            MtnEnvironment.PRODUCTION
        }
    }
}
