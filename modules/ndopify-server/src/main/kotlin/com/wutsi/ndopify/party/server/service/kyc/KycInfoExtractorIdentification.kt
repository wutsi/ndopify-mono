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
import java.time.Clock
import java.time.LocalDate

@Service
class KycInfoExtractorIdentification(
    @Qualifier(ChatClients.VISION) private val client: ChatClient,
    private val clock: Clock,
) : KycInfoExtractor {
    companion object {
        const val PROMPT = """
            You are an expert in identity verification.
            You will be provided images of identity documents.
            Your task is to extract the following information from the identity document:
            - Type: Type if identification document ({{ID_TYPES}})
            - Number: Identification number of the document
            - Fist name: First name of the holder of the document
            - Last name: Last name of the holder of the document
            - Country Code: 2 letter ISO code of the country that issued the document
            - Date of birth: The holder's date of birth in YYYY-MM-DD format
            - Issue date: The document's issue date in YYYY-MM-DD format
            - Expiry date: Expiry date of the document in YYYY-MM-DD format
            - Sides present: The sides of the document visible among the provided images, among "FRONT" and "BACK"
            - valid: true if the document is valid, false otherwise
                - Do not consider expired document as invalid, but provide the expiry date.
                - Consider the document invalid when:
                    - it looks forged or tampered
                    - image is blurry
                    - information is not readable.
                    - if any image of the document is missing (front or back)
                    - other reasons that make the document invalid.
            - Reason for invalidity: If the document is invalid, provide a reason for invalidity. If the document is valid, do not include this field.
            - confidence: A score between 0..1 indicating the confidence of your assessment. 1 means you are very confident, 0 means you are not confident at all.
            - fieldConfidences: A score between 0..1 for each extracted field, keyed by its JSON name.

            Return the information in the following JSON format:
            {
                "type": "PASSPORT",
                "number": "123456789",
                "firstName": "John",
                "lastName": "Doe",
                "countryCode": "US",
                "dateOfBirth": "1980-01-01",
                "issueDate": "2020-01-01",
                "expiryDate": "2030-01-01",
                "sidesPresent": ["FRONT"],
                "valid": false,
                "invalidityReason": "Document is expired",
                "confidence": 0.5,
                "fieldConfidences": {"number": 0.9, "firstName": 0.8, "lastName": 0.8}
            }

            ## Image Requirements
            - For National ID, Driver License, Resident Card, the front and back images of the document must be provided.
            - For Passport, only the front image of the document must be provided.

            ## Additional Information
            - Today's date is {{TODAY}}.
        """
    }

    /**
     * The prompt's instructions go in the system message and the user message carries the images only (#356).
     * Spring AI builds no user message out of media alone (`user { media }` drops it), so the message is built
     * explicitly; the output-format text Spring AI adds for the entity conversion is its own, never the prompt.
     * The mandate document reading shares this call: its [KycInfo] contract is unchanged.
     */
    override fun extract(images: List<File>): KycInfo {
        val instructions = PROMPT
            .replace("{{ID_TYPES}}", IdentificationType.entries.joinToString(", ") { it.name })
            .replace("{{TODAY}}", LocalDate.now(clock).toString())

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
