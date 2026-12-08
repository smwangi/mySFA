/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package com.samwan.mysfa.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 *
 * @author smwangi
 */
@Entity(name = "ContactTypes")
@Table(name = "ContactTypes")
@NamedQueries({
    @NamedQuery(name = "ContactTypes.findAll", query = "SELECT c FROM ContactTypes c")
    , @NamedQuery(name = "ContactTypes.findByContactTypeId", query = "SELECT c FROM ContactTypes c WHERE c.contactTypeId = :contactTypeId")
    , @NamedQuery(name = "ContactTypes.findByCType", query = "SELECT c FROM ContactTypes c WHERE c.cType = :cType")
    , @NamedQuery(name = "Contacttypes.findByIsactive", query = "SELECT c FROM ContactTypes c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "ContactTypes.findByIsdeleted", query = "SELECT c FROM ContactTypes c WHERE c.isdeleted = :isdeleted")})
public class ContactTypes implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "CONTACT_TYPE_ID", nullable = false)
    private Long contactTypeId;
    @Size(max = 20)
    @Column(name = "C_TYPE", length = 20)
    private String cType;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;

    public ContactTypes() {
    }

    public ContactTypes(Long contactTypeId) {
        this.contactTypeId = contactTypeId;
    }

    public Long getContactTypeId() {
        return contactTypeId;
    }

    public void setContactTypeId(Long contactTypeId) {
        this.contactTypeId = contactTypeId;
    }

    public String getCType() {
        return cType;
    }

    public void setCType(String cType) {
        this.cType = cType;
    }

    public BigInteger getIsactive() {
        return isactive;
    }

    public void setIsactive(BigInteger isactive) {
        this.isactive = isactive;
    }

    public BigInteger getIsdeleted() {
        return isdeleted;
    }

    public void setIsdeleted(BigInteger isdeleted) {
        this.isdeleted = isdeleted;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (contactTypeId != null ? contactTypeId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof ContactTypes)) {
            return false;
        }
        ContactTypes other = (ContactTypes) object;
        if ((this.contactTypeId == null && other.contactTypeId != null) || (this.contactTypeId != null && !this.contactTypeId.equals(other.contactTypeId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.ContactTypes[ contactTypeId=" + contactTypeId + " ]";
    }
    
}
