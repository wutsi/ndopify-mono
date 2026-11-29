package com.wutsi.ndopify.party.server.service.kyc

import com.wutsi.ndopify.party.dto.IdentificationType
import com.wutsi.ndopify.party.server.service.KycInfoExtractor
import com.wutsi.ndopify.platform.ai.ChatClients
import com.wutsi.ndopify.platform.util.MimeUtils
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.messages.UserMessage
import org.springframework.ai.content.Media
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.io.FileSystemResource
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import java.io.File

@Service
class KycInfoExtractorSelfie(
    @Qualifier(ChatClients.VISION) private val client: ChatClient,
) : KycInfoExtractor {
    companion object {
        const val PROMPT = """
            You are an expert in selfie verification.
            You will be provided images of identity documents and a selfie of the person.
            Your task is to make sure that the selfie matches the identity document to extract the following information from the identity document:
            - Type: Type if identification document ({{ID_TYPES}})
            - valid: true if the selfie matches the identity document, false otherwise
            - Reason for invalidity: If the document is invalid, provide a reason for invalidity. If the document is valid, do not include this field.
            - confidence: A score between 0..1 indicating the confidence of your assessment. 1 means you are very confident, 0 means you are not confident at all.

            Return the information in the following JSON format:
            {
                "type": "PASSPORT",
                "valid": false,
                "invalidityReason": "Document is expired",
                "confidence": 0.5
            }
        """
    }

    /**
     * The prompt's instructions go in the system message and the user message carries the images only (#356).
     * Spring AI builds no user message out of media alone (`user { media }` drops it), so the message is built
     * explicitly; the output-format text Spring AI adds for the entity conversion is its own, never the prompt.
     */
    override fun extract(images: List<File>): KycInfo {
        val instructions = PROMPT
            .replace("{{ID_TYPES}}", IdentificationType.entries.joinToString(", ") { it.name })

        val media = images.map { file ->
            Media(
                MediaType.parseMediaType(MimeUtils.getMimeTypeFromExtension(file.extension)),
                FileSystemResource(file),
            )
        }

        return client.prompt()
            .system(instructions)
            .messages(UserMessage.builder().media(media).build())
            .call()
            .entity(KycInfo::class.java)
            ?: KycInfo()
    }
}
