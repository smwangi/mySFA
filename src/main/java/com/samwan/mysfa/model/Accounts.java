/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package com.samwan.mysfa.model;

import java.io.Serializable;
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
@Table(name = "ACCOUNTS")
@NamedQueries({
    @NamedQuery(name = "Accounts.findAll", query = "SELECT c FROM Accounts c")
    , @NamedQuery(name = "Accounts.findByAccountId", query = "SELECT c FROM Accounts c WHERE c.accountId = :accountId")
    , @NamedQuery(name = "Accounts.findByCountryIdFk", query = "SELECT c FROM Accounts c WHERE c.countryIdFk = :countryIdFk")
    , @NamedQuery(name = "Accounts.findByCountyIdFk", query = "SELECT c FROM Accounts c WHERE c.countyIdFk = :countyIdFk")
    , @NamedQuery(name = "Accounts.findByIndustryIdFk", query = "SELECT c FROM Accounts c WHERE c.industryIdFk = :industryIdFk")
    , @NamedQuery(name = "Accounts.findByAName", query = "SELECT c FROM Accounts c WHERE c.aName = :aName")
    , @NamedQuery(name = "Accounts.findByADescription", query = "SELECT c FROM Accounts c WHERE c.aDescription = :aDescription")
    , @NamedQuery(name = "Accounts.findByAEmail", query = "SELECT c FROM Accounts c WHERE c.aEmail = :aEmail")
    , @NamedQuery(name = "Accounts.findByAPhone", query = "SELECT c FROM Accounts c WHERE c.aPhone = :aPhone")
    , @NamedQuery(name = "Accounts.findByAWebsite", query = "SELECT c FROM Accounts c WHERE c.aWebsite = :aWebsite")
    , @NamedQuery(name = "Accounts.findByAPaddress", query = "SELECT c FROM Accounts c WHERE c.aPaddress = :aPaddress")
    , @NamedQuery(name = "Accounts.findByAAddress", query = "SELECT c FROM Accounts c WHERE c.aAddress = :aAddress")
    , @NamedQuery(name = "Accounts.findByAddedby", query = "SELECT c FROM Accounts c WHERE c.addedby = :addedby")
    , @NamedQuery(name = "Accounts.findByDateadded", query = "SELECT c FROM Accounts c WHERE c.dateadded = :dateadded")
    , @NamedQuery(name = "Accounts.findByIsactive", query = "SELECT c FROM Accounts c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "Accounts.findByIsdeleted", query = "SELECT c FROM Accounts c WHERE c.isdeleted = :isdeleted")
    , @NamedQuery(name = "Accounts.findByAccountTypeIdFk", query = "SELECT c FROM Accounts c WHERE c.accountTypeIdFk = :accountTypeIdFk")
    , @NamedQuery(name = "Accounts.findByAssignedto", query = "SELECT c FROM Accounts c WHERE c.assignedto = :assignedto")
    , @NamedQuery(name = "Accounts.findByRegionId", query = "SELECT c FROM Accounts c WHERE c.regionId = :regionId")})
public class Accounts implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "ACCOUNT_ID", nullable = false)
    private Long accountId;
    @Column(name = "COUNTRY_ID_FK")
    private BigInteger countryIdFk;
    @Column(name = "COUNTY_ID_FK")
    private BigInteger countyIdFk;
    @Column(name = "INDUSTRY_ID_FK")
    private BigInteger industryIdFk;
    @Size(max = 300)
    @Column(name = "A_NAME", length = 300)
    private String aName;
    @Size(max = 355)
    @Column(name = "A_DESCRIPTION", length = 355)
    private String aDescription;
    @Size(max = 200)
    @Column(name = "A_EMAIL", length = 200)
    private String aEmail;
    @Size(max = 200)
    @Column(name = "A_PHONE", length = 200)
    private String aPhone;
    @Size(max = 100)
    @Column(name = "A_WEBSITE", length = 100)
    private String aWebsite;
    @Size(max = 255)
    @Column(name = "A_PADDRESS", length = 255)
    private String aPaddress;
    @Size(max = 255)
    @Column(name = "A_ADDRESS", length = 255)
    private String aAddress;
    @Column(name = "ADDEDBY")
    private BigInteger addedby;
    @Column(name = "DATEADDED")
    private Date dateadded;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;
    @Column(name = "ACCOUNT_TYPE_ID_FK")
    private BigInteger accountTypeIdFk;
    @Column(name = "ASSIGNEDTO")
    private BigInteger assignedto;
    @Column(name = "REGION_ID")
    private BigInteger regionId;

    public Accounts() {
    }

    public Accounts(Long accountId) {
        this.accountId = accountId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public BigInteger getCountryIdFk() {
        return countryIdFk;
    }

    public void setCountryIdFk(BigInteger countryIdFk) {
        this.countryIdFk = countryIdFk;
    }

    public BigInteger getCountyIdFk() {
        return countyIdFk;
    }

    public void setCountyIdFk(BigInteger countyIdFk) {
        this.countyIdFk = countyIdFk;
    }

    public BigInteger getIndustryIdFk() {
        return industryIdFk;
    }

    public void setIndustryIdFk(BigInteger industryIdFk) {
        this.industryIdFk = industryIdFk;
    }

    public String getAName() {
        return aName;
    }

    public void setAName(String aName) {
        this.aName = aName;
    }

    public String getADescription() {
        return aDescription;
    }

    public void setADescription(String aDescription) {
        this.aDescription = aDescription;
    }

    public String getAEmail() {
        return aEmail;
    }

    public void setAEmail(String aEmail) {
        this.aEmail = aEmail;
    }

    public String getAPhone() {
        return aPhone;
    }

    public void setAPhone(String aPhone) {
        this.aPhone = aPhone;
    }

    public String getAWebsite() {
        return aWebsite;
    }

    public void setAWebsite(String aWebsite) {
        this.aWebsite = aWebsite;
    }

    public String getAPaddress() {
        return aPaddress;
    }

    public void setAPaddress(String aPaddress) {
        this.aPaddress = aPaddress;
    }

    public String getAAddress() {
        return aAddress;
    }

    public void setAAddress(String aAddress) {
        this.aAddress = aAddress;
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

    public BigInteger getAccountTypeIdFk() {
        return accountTypeIdFk;
    }

    public void setAccountTypeIdFk(BigInteger accountTypeIdFk) {
        this.accountTypeIdFk = accountTypeIdFk;
    }

    public BigInteger getAssignedto() {
        return assignedto;
    }

    public void setAssignedto(BigInteger assignedto) {
        this.assignedto = assignedto;
    }

    public BigInteger getRegionId() {
        return regionId;
    }

    public void setRegionId(BigInteger regionId) {
        this.regionId = regionId;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (accountId != null ? accountId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Accounts)) {
            return false;
        }
        Accounts other = (Accounts) object;
        if ((this.accountId == null && other.accountId != null) || (this.accountId != null && !this.accountId.equals(other.accountId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.Accounts[ accountId=" + accountId + " ]";
    }
    
}
