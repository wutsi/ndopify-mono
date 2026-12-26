package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.mandate.dto.Assignment
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import org.springframework.stereotype.Component

/**
 * Who may read the world's mandates, assignments and customers (the contracts are [ContractAccess]'s): the server's rules, copied, for the
 * signed-in persona. Each check answers `404` for an id the world doesn't hold, then `403` with the server's code.
 * The `403` is the server's answer, not a not-found, so that the sandbox shows no state the server does not produce.
 * - a mandate: its agent, or the agent it is offered to (a `PENDING` assignment) — `MandateAccessService.ensureCanRead`;
 *   its owner check, co-brokerage share and documents: its agent only (`ensureCanUpdate`);
 * - an assignment: its agent (`AssignmentAccessService`);
 * - a customer: the agent of one of its mandates (`CustomerAccessService`), `403 HTTP_ACCESS_DENIED` otherwise.
 */
@Component
class MandateAccess(
    private val current: CurrentPersona,
    private val world: SandboxMandates,
) {
    fun agentId(): Long = current.agent().id

    /** The persona's agent id, or null for a persona with no agent (the contract party) or an anonymous visitor. */
    fun agentIdOrNull(): Long? = current.getOrNull()?.agent?.id

    /** The mandates the persona may read: its own and those offered to it. */
    fun isReadable(mandate: Mandate): Boolean = isAgent(mandate) || isOffered(mandate)

    fun isAgent(mandate: Mandate): Boolean = mandate.agentId != null && mandate.agentId == agentId()

    fun isOffered(mandate: Mandate): Boolean {
        val agentId = agentId()
        return world.assignments.any {
            it.mandateId == mandate.id && it.agentId == agentId && it.status == AssignmentStatus.PENDING
        }
    }

    fun readMandate(id: Long): Mandate {
        val mandate = findMandate(id)
        if (!isReadable(mandate)) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
        return mandate
    }

    fun ownMandate(id: Long): Mandate {
        val mandate = findMandate(id)
        if (!isAgent(mandate)) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
        return mandate
    }

    fun readAssignment(id: Long): Assignment {
        val assignment = world.assignments.firstOrNull { it.id == id }
            ?: throw NotFoundException(ErrorCode.ASSIGNMENT_NOT_FOUND)
        if (assignment.agentId != agentId()) throw AccessDeniedException(ErrorCode.ASSIGNMENT_ACCESS_DENIED)
        return assignment
    }

    fun readCustomer(id: Long): Customer {
        val customer = world.customers.firstOrNull { it.id == id }
            ?: throw NotFoundException(ErrorCode.CUSTOMER_NOT_FOUND)
        if (world.mandates.none { it.customerId == id && isAgent(it) }) {
            throw AccessDeniedException(ErrorCode.HTTP_ACCESS_DENIED)
        }
        return customer
    }

    private fun findMandate(id: Long): Mandate =
        world.mandates.firstOrNull { it.id == id } ?: throw NotFoundException(ErrorCode.MANDATE_NOT_FOUND)
}
