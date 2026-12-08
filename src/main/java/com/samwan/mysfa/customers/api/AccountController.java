package com.samwan.mysfa.customers.api;

import static com.samwan.mysfa.customers.domain.Account.DESCRIPTION_MAX;
import static com.samwan.mysfa.customers.domain.Account.EMAIL_MAX;
import static com.samwan.mysfa.customers.domain.Account.NAME_MAX;
import static com.samwan.mysfa.customers.domain.Account.WEBSITE_MAX;

import com.samwan.mysfa.customers.application.AccountService;
import com.samwan.mysfa.customers.application.AccountService.AccountDetails;
import com.samwan.mysfa.customers.application.AccountService.AccountFilter;
import com.samwan.mysfa.customers.application.ContactService;
import com.samwan.mysfa.customers.domain.Account;
import com.samwan.mysfa.customers.domain.Contact;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Accounts: the organisations mySFA sells to. Callers see only the accounts in their scope:
 * reps their own, managers their team's, admins and integrations all (ADR 0011). Anything else
 * is 404.
 */
@RestController
@RequestMapping("/api/v1/accounts")
@Tag(name = "Accounts", description = "Customer organisations, scoped to the caller's own or team's accounts.")
public class AccountController {

    public record AccountResponse(
            UUID id, String name, UUID accountTypeId, UUID industryId, UUID ratingId,
            String website, String email, String phone, String description,
            AddressDto physicalAddress, AddressDto postalAddress,
            UUID countryId, UUID regionId,
            @Schema(description = "The member of staff responsible; null if unassigned") UUID ownerId,
            boolean active, Instant createdAt, String createdBy, Instant updatedAt, String updatedBy) {

        static AccountResponse of(Account a) {
            return new AccountResponse(a.getId(), a.name(), a.accountTypeId(), a.industryId(), a.ratingId(),
                    a.website(), a.email(), a.phone(), a.description(),
                    AddressDto.of(a.physicalAddress()), AddressDto.of(a.postalAddress()),
                    a.countryId(), a.regionId(), a.ownerId(), a.isActive(),
                    a.createdAt(), a.createdBy(), a.updatedAt(), a.updatedBy());
        }
    }

    public record CreateAccountRequest(
            @NotBlank @Size(max = NAME_MAX) String name,
            UUID accountTypeId, UUID industryId, UUID ratingId,
            @Size(max = WEBSITE_MAX) @Pattern(regexp = Formats.WEB_URL) String website,
            @Email @Size(max = EMAIL_MAX) String email,
            @Size(max = 32) @Pattern(regexp = Formats.PHONE) String phone,
            @Size(max = DESCRIPTION_MAX) String description,
            @Valid AddressDto physicalAddress, @Valid AddressDto postalAddress,
            UUID countryId, UUID regionId,
            @Schema(description = "Defaults to the caller") UUID ownerId,
            @Schema(description = "Defaults to true") Boolean active) {

        AccountDetails details() {
            return new AccountDetails(name, accountTypeId, industryId, ratingId, website, email, phone, description,
                    AddressDto.toDomain(physicalAddress), AddressDto.toDomain(postalAddress), countryId, regionId,
                    ownerId, active == null || active);
        }
    }

    /** The editable fields of an account: the document a {@code PATCH} merges into. */
    public record AccountDocument(
            @NotBlank @Size(max = NAME_MAX) String name,
            UUID accountTypeId, UUID industryId, UUID ratingId,
            @Size(max = WEBSITE_MAX) @Pattern(regexp = Formats.WEB_URL) String website,
            @Email @Size(max = EMAIL_MAX) String email,
            @Size(max = 32) @Pattern(regexp = Formats.PHONE) String phone,
            @Size(max = DESCRIPTION_MAX) String description,
            @Valid AddressDto physicalAddress, @Valid AddressDto postalAddress,
            UUID countryId, UUID regionId, UUID ownerId,
            @NotNull Boolean active) {

        static AccountDocument of(Account a) {
            return new AccountDocument(a.name(), a.accountTypeId(), a.industryId(), a.ratingId(), a.website(), a.email(),
                    a.phone(), a.description(), AddressDto.of(a.physicalAddress()), AddressDto.of(a.postalAddress()),
                    a.countryId(), a.regionId(), a.ownerId(), a.isActive());
        }

        AccountDetails details() {
            return new AccountDetails(name, accountTypeId, industryId, ratingId, website, email, phone, description,
                    AddressDto.toDomain(physicalAddress), AddressDto.toDomain(postalAddress), countryId, regionId,
                    ownerId, active);
        }
    }

    private final AccountService accounts;
    private final ContactService contacts;
    private final MergePatcher patcher;

    public AccountController(AccountService accounts, ContactService contacts, MergePatcher patcher) {
        this.accounts = accounts;
        this.contacts = contacts;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List accounts", description = "Accounts in the caller's scope, in creation order.")
    public CursorPage<AccountResponse> list(
            @Parameter(description = "Matches any part of the name, ignoring case") @RequestParam(required = false) String name,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) UUID accountTypeId,
            @RequestParam(required = false) UUID industryId,
            @RequestParam(required = false) UUID countryId,
            @RequestParam(required = false) UUID regionId,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        AccountFilter filter = new AccountFilter(active, ownerId, accountTypeId, industryId, countryId, regionId, name);
        return CursorPage.of(accounts.list(filter, page.after(), page.fetchSize()), page, Account::getId, AccountResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an account")
    public ResponseEntity<AccountResponse> get(@PathVariable UUID id) {
        return Responses.ok(accounts.get(id), AccountResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create an account", description = "Owned by the caller unless ownerId says otherwise.")
    public ResponseEntity<AccountResponse> create(@Valid @RequestBody CreateAccountRequest request) {
        return Responses.created(accounts.create(request.details()), AccountResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change an account", description = "JSON Merge Patch with If-Match. Change ownerId to reassign it.")
    public ResponseEntity<AccountResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Account account = accounts.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(AccountDocument.of(current), patch, AccountDocument.class).details();
        });
        return Responses.ok(account, AccountResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an account", description = "Also deletes its contacts. Requires If-Match. Not for reps: deactivate instead.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        accounts.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/contacts")
    @Operation(summary = "List an account's contacts")
    public CursorPage<ContactController.ContactResponse> listContacts(
            @PathVariable UUID id,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(contacts.list(id, active, null, page.after(), page.fetchSize()), page,
                Contact::getId, ContactController.ContactResponse::of);
    }

    @PostMapping("/{id}/contacts")
    @Operation(summary = "Add a contact to an account")
    public ResponseEntity<ContactController.ContactResponse> createContact(
            @PathVariable UUID id, @Valid @RequestBody ContactController.CreateContactRequest request) {
        Contact contact = contacts.create(id, request.details());
        return ResponseEntity.created(java.net.URI.create("/api/v1/contacts/" + contact.getId()))
                .eTag(ETags.of(contact.version()))
                .body(ContactController.ContactResponse.of(contact));
    }
}
