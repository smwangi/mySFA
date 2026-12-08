package com.samwan.mysfa.customers.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "contact_emails")
public class ContactEmail extends ContactPoint {

    public static final int ADDRESS_MAX = 254;

    @Column(nullable = false, updatable = false, length = ADDRESS_MAX)
    private String address;

    protected ContactEmail() {
    }

    ContactEmail(UUID id, Contact contact, String address) {
        super(id, contact);
        this.address = normalize(address);
    }

    static String normalize(String address) {
        String value = Texts.required(address, "email", ADDRESS_MAX).toLowerCase(Locale.ROOT);
        if (!value.contains("@")) {
            throw new IllegalArgumentException("Invalid email: " + address);
        }
        return value;
    }

    public String address() { return address; }
}
