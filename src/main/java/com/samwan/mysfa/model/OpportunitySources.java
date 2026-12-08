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
@Entity
@Table(name = "OpportunitySources")//, catalog = "", schema = "TANGAZOLETUCRM")
@NamedQueries({
    @NamedQuery(name = "OpportunitySources.findAll", query = "SELECT c FROM OpportunitySources c")
    , @NamedQuery(name = "OpportunitySources.findBySourceId", query = "SELECT c FROM OpportunitySources c WHERE c.sourceId = :sourceId")
    , @NamedQuery(name = "OpportunitySources.findBySName", query = "SELECT c FROM OpportunitySources c WHERE c.sName = :sName")
    , @NamedQuery(name = "OpportunitySources.findByIsactive", query = "SELECT c FROM OpportunitySources c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "OpportunitySources.findByIsdeleted", query = "SELECT c FROM OpportunitySources c WHERE c.isdeleted = :isdeleted")})
public class OpportunitySources implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "SOURCE_ID", nullable = false)
    private Long sourceId;
    @Size(max = 20)
    @Column(name = "S_NAME", length = 20)
    private String sName;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;

    public OpportunitySources() {
    }

    public OpportunitySources(Long sourceId) {
        this.sourceId = sourceId;
    }

    public Long getSourceId() {
        return sourceId;
    }

    public void setSourceId(Long sourceId) {
        this.sourceId = sourceId;
    }

    public String getSName() {
        return sName;
    }

    public void setSName(String sName) {
        this.sName = sName;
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
        hash += (sourceId != null ? sourceId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof OpportunitySources)) {
            return false;
        }
        OpportunitySources other = (OpportunitySources) object;
        if ((this.sourceId == null && other.sourceId != null) || (this.sourceId != null && !this.sourceId.equals(other.sourceId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.Opportunitysources[ sourceId=" + sourceId + " ]";
    }
    
}
