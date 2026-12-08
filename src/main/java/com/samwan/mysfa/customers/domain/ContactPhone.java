package com.samwan.mysfa.customers.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "contact_phones")
public class ContactPhone extends ContactPoint {

    public static final int NUMBER_MAX = 32;

    /** As entered, e.g. {@code +254 712 345678}. */
    @Column(nullable = false, length = NUMBER_MAX)
    private String number;

    protected ContactPhone() {
    }

    ContactPhone(UUID id, Contact contact, String number) {
        super(id, contact);
        this.number = Texts.required(number, "phone", NUMBER_MAX);
    }

    /** Digits only (keeping a leading +), so "+254 712-345678" and "+254712345678" are the same number. */
    static String key(String number) {
        String digits = number.replaceAll("[^0-9]", "");
        return number.strip().startsWith("+") ? "+" + digits : digits;
    }

    void renumber(String newNumber) {
        this.number = Texts.required(newNumber, "phone", NUMBER_MAX);
    }

    public String number() { return number; }
}
