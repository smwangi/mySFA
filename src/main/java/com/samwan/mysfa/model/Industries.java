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
@Table(name = "INDUSTRIES")//, catalog = "", schema = "TANGAZOLETUCRM")
@NamedQueries({
    @NamedQuery(name = "Industries.findAll", query = "SELECT c FROM Industries c")
    , @NamedQuery(name = "Industries.findByIndustryId", query = "SELECT c FROM Industries c WHERE c.industryId = :industryId")
    , @NamedQuery(name = "Industries.findByIName", query = "SELECT c FROM Industries c WHERE c.iName = :iName")
    , @NamedQuery(name = "Industries.findByIsactive", query = "SELECT c FROM Industries c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "Industries.findByIsdeleted", query = "SELECT c FROM Industries c WHERE c.isdeleted = :isdeleted")
    , @NamedQuery(name = "Industries.findByColor", query = "SELECT c FROM Industries c WHERE c.color = :color")
    , @NamedQuery(name = "Industries.findByBgcolor", query = "SELECT c FROM Industries c WHERE c.bgcolor = :bgcolor")})
public class Industries implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "INDUSTRY_ID", nullable = false)
    private Long industryId;
    @Size(max = 200)
    @Column(name = "I_NAME", length = 200)
    private String iName;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;
    @Size(max = 20)
    @Column(name = "COLOR", length = 20)
    private String color;
    @Size(max = 20)
    @Column(name = "BGCOLOR", length = 20)
    private String bgcolor;

    public Industries() {
    }

    public Industries(Long industryId) {
        this.industryId = industryId;
    }

    public Long getIndustryId() {
        return industryId;
    }

    public void setIndustryId(Long industryId) {
        this.industryId = industryId;
    }

    public String getIName() {
        return iName;
    }

    public void setIName(String iName) {
        this.iName = iName;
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

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getBgcolor() {
        return bgcolor;
    }

    public void setBgcolor(String bgcolor) {
        this.bgcolor = bgcolor;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (industryId != null ? industryId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Industries)) {
            return false;
        }
        Industries other = (Industries) object;
        if ((this.industryId == null && other.industryId != null) || (this.industryId != null && !this.industryId.equals(other.industryId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.Industries[ industryId=" + industryId + " ]";
    }
    
}
