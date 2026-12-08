package com.samwan.mysfa.customers.api;

import static com.samwan.mysfa.customers.domain.Contact.JOB_TITLE_MAX;
import static com.samwan.mysfa.customers.domain.Contact.NAME_MAX;

import com.samwan.mysfa.customers.application.ContactService;
import com.samwan.mysfa.customers.application.ContactService.ContactDetails;
import com.samwan.mysfa.customers.domain.Contact;
import com.samwan.mysfa.customers.domain.ContactEmail;
import com.samwan.mysfa.customers.domain.ContactPhone;
import com.samwan.mysfa.customers.domain.ContactPointLabel;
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
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * People at accounts. A contact is visible exactly when its account is. Create contacts with
 * {@code POST /api/v1/accounts/{id}/contacts}.
 */
@RestController
@RequestMapping("/api/v1/contacts")
@Tag(name = "Contacts", description = "People at accounts, with any number of labelled emails and phone numbers.")
public class ContactController {

    /** @param primary at most one per contact; the first is primary when none is marked */
    public record EmailDto(
            @NotBlank @Email @Size(max = ContactEmail.ADDRESS_MAX) String address,
            @Schema(description = "Defaults to WORK") ContactPointLabel label,
            Boolean primary) {

        static EmailDto of(ContactEmail e) {
            return new EmailDto(e.address(), e.label(), e.isPrimary());
        }

        Contact.EmailInput input() {
            return new Contact.EmailInput(address, label, Boolean.TRUE.equals(primary));
        }
    }

    public record PhoneDto(
            @Schema(example = "+254 712 345678") @NotBlank @Size(max = ContactPhone.NUMBER_MAX) @Pattern(regexp = Formats.PHONE) String number,
            @Schema(description = "Defaults to WORK") ContactPointLabel label,
            Boolean primary) {

        static PhoneDto of(ContactPhone p) {
            return new PhoneDto(p.number(), p.label(), p.isPrimary());
        }

        Contact.PhoneInput input() {
            return new Contact.PhoneInput(number, label, Boolean.TRUE.equals(primary));
        }
    }

    public record ContactResponse(UUID id, UUID accountId, String firstName, String lastName, String jobTitle,
            UUID contactTypeId, List<EmailDto> emails, List<PhoneDto> phones, boolean active,
            Instant createdAt, Instant updatedAt) {

        static ContactResponse of(Contact c) {
            return new ContactResponse(c.getId(), c.accountId(), c.firstName(), c.lastName(), c.jobTitle(),
                    c.contactTypeId(), c.emails().stream().map(EmailDto::of).toList(),
                    c.phones().stream().map(PhoneDto::of).toList(), c.isActive(), c.createdAt(), c.updatedAt());
        }
    }

    public record CreateContactRequest(
            @NotBlank @Size(max = NAME_MAX) String firstName,
            @Size(max = NAME_MAX) String lastName,
            @Size(max = JOB_TITLE_MAX) String jobTitle,
            UUID contactTypeId,
            @Size(max = Contact.MAX_POINTS) List<@Valid @NotNull EmailDto> emails,
            @Size(max = Contact.MAX_POINTS) List<@Valid @NotNull PhoneDto> phones,
            @Schema(description = "Defaults to true") Boolean active) {

        ContactDetails details() {
            return new ContactDetails(firstName, lastName, jobTitle, contactTypeId, inputs(emails, EmailDto::input),
                    inputs(phones, PhoneDto::input), active == null || active);
        }
    }

    /** The editable fields of a contact. {@code emails} and {@code phones} are replaced as a whole. */
    public record ContactDocument(
            @NotBlank @Size(max = NAME_MAX) String firstName,
            @Size(max = NAME_MAX) String lastName,
            @Size(max = JOB_TITLE_MAX) String jobTitle,
            UUID contactTypeId,
            @Size(max = Contact.MAX_POINTS) List<@Valid @NotNull EmailDto> emails,
            @Size(max = Contact.MAX_POINTS) List<@Valid @NotNull PhoneDto> phones,
            @NotNull Boolean active) {

        static ContactDocument of(Contact c) {
            return new ContactDocument(c.firstName(), c.lastName(), c.jobTitle(), c.contactTypeId(),
                    c.emails().stream().map(EmailDto::of).toList(), c.phones().stream().map(PhoneDto::of).toList(),
                    c.isActive());
        }

        ContactDetails details() {
            return new ContactDetails(firstName, lastName, jobTitle, contactTypeId, inputs(emails, EmailDto::input),
                    inputs(phones, PhoneDto::input), active);
        }
    }

    private final ContactService contacts;
    private final MergePatcher patcher;

    public ContactController(ContactService contacts, MergePatcher patcher) {
        this.contacts = contacts;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List contacts", description = "Contacts of the accounts in the caller's scope.")
    public CursorPage<ContactResponse> list(
            @RequestParam(required = false) UUID accountId,
            @Parameter(description = "Matches any part of the first or last name, ignoring case") @RequestParam(required = false) String name,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(contacts.list(accountId, active, name, page.after(), page.fetchSize()), page,
                Contact::getId, ContactResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a contact")
    public ResponseEntity<ContactResponse> get(@PathVariable UUID id) {
        return Responses.ok(contacts.get(id), ContactResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a contact", description = "JSON Merge Patch with If-Match; emails and phones are replaced as a whole.")
    public ResponseEntity<ContactResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Contact contact = contacts.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(ContactDocument.of(current), patch, ContactDocument.class).details();
        });
        return Responses.ok(contact, ContactResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a contact", description = "Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        contacts.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }

    private static <D, I> List<I> inputs(List<D> dtos, java.util.function.Function<D, I> toInput) {
        return dtos == null ? List.of() : dtos.stream().map(toInput).toList();
    }
}
