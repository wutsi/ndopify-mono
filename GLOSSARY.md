# Ndopify

Ndopify matches a customer's mandate to the right agent and follows it to a closed deal. This glossary holds the
terms that are specific to the product; the general engineering vocabulary lives in the rule sets.

## Language

**Operator**:
Ndopify support or engineering staff holding the admin role, who investigates a tenant's data read-only.
_Avoid_: Admin, support user, back-office user

**API key**:
A credential of one **Operator**, bound to that operator's tenant and an environment, exchanged for a short-lived
read-only session. It is never a separate service account.
_Avoid_: Token, password, secret key

**Scope**:
A key's read breadth: full (a human) or search (de-identified, for the agent).
_Avoid_: Permission, role

**Investigation**:
A read-only series of searches and reads that answers a question about a tenant's data.
_Avoid_: Query, report, export
