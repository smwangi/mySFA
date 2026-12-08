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
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 *
 * @author smwangi
 */
@Entity
@Table(name = "OpportunityTypes")//, catalog = "", schema = "TANGAZOLETUCRM")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
@NamedQueries({
    @NamedQuery(name = "OpportunityTypes.findAll", query = "SELECT c FROM OpportunityTypes c")
    , @NamedQuery(name = "OpportunityTypes.findByTypeId", query = "SELECT c FROM OpportunityTypes c WHERE c.typeId = :typeId")
    , @NamedQuery(name = "OpportunityTypes.findByType", query = "SELECT c FROM OpportunityTypes c WHERE c.type = :type")
    , @NamedQuery(name = "OpportunityTypes.findByIsactive", query = "SELECT c FROM OpportunityTypes c WHERE c.isactive = :isactive")})
public class OpportunityTypes implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "TYPE_ID", nullable = false)
    private Long typeId;
    @Size(max = 200)
    @Column(name = "TYPE", length = 200)
    private String type;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;

    public OpportunityTypes() {
    }

    public OpportunityTypes(Long typeId) {
        this.typeId = typeId;
    }

    public Long getTypeId() {
        return typeId;
    }

    public void setTypeId(Long typeId) {
        this.typeId = typeId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public BigInteger getIsactive() {
        return isactive;
    }

    public void setIsactive(BigInteger isactive) {
        this.isactive = isactive;
    }
    @Override
    public int hashCode() {
        int hash = 0;
        hash += (typeId != null ? typeId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof OpportunityTypes)) {
            return false;
        }
        OpportunityTypes other = (OpportunityTypes) object;
        if ((this.typeId == null && other.typeId != null) || (this.typeId != null && !this.typeId.equals(other.typeId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.OpportunityTypes[ typeId=" + typeId + " ]";
    }
    
}
