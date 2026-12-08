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
@Entity(name = "AccountRatings")
@Table(name = "AccountRatings")
@NamedQueries({
    @NamedQuery(name = "AccountRatings.findAll", query = "SELECT c FROM AccountRatings c")
    , @NamedQuery(name = "AccountRatings.findByRatingId", query = "SELECT c FROM AccountRatings c WHERE c.ratingId = :ratingId")
    , @NamedQuery(name = "AccountRatings.findByRName", query = "SELECT c FROM AccountRatings c WHERE c.rName = :rName")
    , @NamedQuery(name = "AccountRatings.findByIsactive", query = "SELECT c FROM AccountRatings c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "AccountRatings.findByIsdeleted", query = "SELECT c FROM AccountRatings c WHERE c.isdeleted = :isdeleted")})
public class AccountRatings implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "RATING_ID", nullable = false)
    private Long ratingId;
    @Size(max = 20)
    @Column(name = "R_NAME", length = 20)
    private String rName;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;

    public AccountRatings() {
    }

    public AccountRatings(Long ratingId) {
        this.ratingId = ratingId;
    }

    public Long getRatingId() {
        return ratingId;
    }

    public void setRatingId(Long ratingId) {
        this.ratingId = ratingId;
    }

    public String getRName() {
        return rName;
    }

    public void setRName(String rName) {
        this.rName = rName;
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
        hash += (ratingId != null ? ratingId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof AccountRatings)) {
            return false;
        }
        AccountRatings other = (AccountRatings) object;
        if ((this.ratingId == null && other.ratingId != null) || (this.ratingId != null && !this.ratingId.equals(other.ratingId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.AccountRatings[ ratingId=" + ratingId + " ]";
    }
    
}
