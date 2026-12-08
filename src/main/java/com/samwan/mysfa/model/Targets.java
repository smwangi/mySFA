/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package com.samwan.mysfa.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Date;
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
@Table(name = "Targets")
@NamedQueries({
    @NamedQuery(name = "Targets.findAll", query = "SELECT c FROM Targets c")
    , @NamedQuery(name = "Targets.findByTargetId", query = "SELECT c FROM Targets c WHERE c.targetId = :targetId")
    , @NamedQuery(name = "Targets.findByCountryIdFk", query = "SELECT c FROM Targets c WHERE c.countryIdFk = :countryIdFk")
    , @NamedQuery(name = "Targets.findByTYear", query = "SELECT c FROM Targets c WHERE c.tYear = :tYear")
    , @NamedQuery(name = "Targets.findByTAmount", query = "SELECT c FROM Targets c WHERE c.tAmount = :tAmount")
    , @NamedQuery(name = "Targets.findByAddedby", query = "SELECT c FROM Targets c WHERE c.addedby = :addedby")
    , @NamedQuery(name = "Targets.findByDateadded", query = "SELECT c FROM Targets c WHERE c.dateadded = :dateadded")
    , @NamedQuery(name = "Targets.findByIsactive", query = "SELECT c FROM Targets c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "Targets.findByIsdeleted", query = "SELECT c FROM Targets c WHERE c.isdeleted = :isdeleted")})
public class Targets implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "TARGET_ID", nullable = false)
    private Long targetId;
    @Column(name = "COUNTRY_ID_FK")
    private BigInteger countryIdFk;
    @Size(max = 20)
    @Column(name = "T_YEAR", length = 20)
    private String tYear;
    @Column(name = "T_AMOUNT")
    private BigInteger tAmount;
    @Column(name = "ADDEDBY")
    private BigInteger addedby;
    @Column(name = "DATEADDED")
    private Date dateadded;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;

    public Targets() {
    }

    public Targets(Long targetId) {
        this.targetId = targetId;
    }

    public Long getTargetId() {
        return targetId;
    }

    public void setTargetId(Long targetId) {
        this.targetId = targetId;
    }

    public BigInteger getCountryIdFk() {
        return countryIdFk;
    }

    public void setCountryIdFk(BigInteger countryIdFk) {
        this.countryIdFk = countryIdFk;
    }

    public String getTYear() {
        return tYear;
    }

    public void setTYear(String tYear) {
        this.tYear = tYear;
    }

    public BigInteger getTAmount() {
        return tAmount;
    }

    public void setTAmount(BigInteger tAmount) {
        this.tAmount = tAmount;
    }

    public BigInteger getAddedby() {
        return addedby;
    }

    public void setAddedby(BigInteger addedby) {
        this.addedby = addedby;
    }

    public Date getDateadded() {
        return dateadded;
    }

    public void setDateadded(Date dateadded) {
        this.dateadded = dateadded;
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
        hash += (targetId != null ? targetId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Targets)) {
            return false;
        }
        Targets other = (Targets) object;
        if ((this.targetId == null && other.targetId != null) || (this.targetId != null && !this.targetId.equals(other.targetId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.Targets[ targetId=" + targetId + " ]";
    }
    
}
