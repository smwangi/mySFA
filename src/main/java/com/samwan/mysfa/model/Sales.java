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
@Table(name = "SALES")//, catalog = "", schema = "TANGAZOLETUCRM")
@NamedQueries({
    @NamedQuery(name = "Sales.findAll", query = "SELECT c FROM Sales c")
    , @NamedQuery(name = "Sales.findBySaleId", query = "SELECT c FROM Sales c WHERE c.saleId = :saleId")
    , @NamedQuery(name = "Sales.findByAccountId", query = "SELECT c FROM Sales c WHERE c.accountId = :accountId")
    , @NamedQuery(name = "Sales.findByProductId", query = "SELECT c FROM Sales c WHERE c.productId = :productId")
    , @NamedQuery(name = "Sales.findBySAmount", query = "SELECT c FROM Sales c WHERE c.sAmount = :sAmount")
    , @NamedQuery(name = "Sales.findBySDate", query = "SELECT c FROM Sales c WHERE c.sDate = :sDate")
    , @NamedQuery(name = "Sales.findBySaleby", query = "SELECT c FROM Sales c WHERE c.saleby = :saleby")
    , @NamedQuery(name = "Sales.findByAddedby", query = "SELECT c FROM Sales c WHERE c.addedby = :addedby")
    , @NamedQuery(name = "Sales.findByDateadded", query = "SELECT c FROM Sales c WHERE c.dateadded = :dateadded")
    , @NamedQuery(name = "Sales.findByIsactive", query = "SELECT c FROM Sales c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "Sales.findByIsdeleted", query = "SELECT c FROM Sales c WHERE c.isdeleted = :isdeleted")})
public class Sales implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "SALE_ID", nullable = false)
    private Long saleId;
    @Column(name = "ACCOUNT_ID")
    private BigInteger accountId;
    @Column(name = "PRODUCT_ID")
    private BigInteger productId;
    @Size(max = 20)
    @Column(name = "S_AMOUNT", length = 20)
    private String sAmount;
    @Column(name = "S_DATE")
    private Date sDate;
    @Column(name = "SALEBY")
    private BigInteger saleby;
    @Column(name = "S_DETAILS", columnDefinition = "text")
    private String sDetails;
    @Column(name = "ADDEDBY")
    private BigInteger addedby;
    @Column(name = "DATEADDED")
    private Date dateadded;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;

    public Sales() {
    }

    public Sales(Long saleId) {
        this.saleId = saleId;
    }

    public Long getSaleId() {
        return saleId;
    }

    public void setSaleId(Long saleId) {
        this.saleId = saleId;
    }

    public BigInteger getAccountId() {
        return accountId;
    }

    public void setAccountId(BigInteger accountId) {
        this.accountId = accountId;
    }

    public BigInteger getProductId() {
        return productId;
    }

    public void setProductId(BigInteger productId) {
        this.productId = productId;
    }

    public String getSAmount() {
        return sAmount;
    }

    public void setSAmount(String sAmount) {
        this.sAmount = sAmount;
    }

    public Date getSDate() {
        return sDate;
    }

    public void setSDate(Date sDate) {
        this.sDate = sDate;
    }

    public BigInteger getSaleby() {
        return saleby;
    }

    public void setSaleby(BigInteger saleby) {
        this.saleby = saleby;
    }

    public String getSDetails() {
        return sDetails;
    }

    public void setSDetails(String sDetails) {
        this.sDetails = sDetails;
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
        hash += (saleId != null ? saleId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Sales)) {
            return false;
        }
        Sales other = (Sales) object;
        if ((this.saleId == null && other.saleId != null) || (this.saleId != null && !this.saleId.equals(other.saleId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.Sales[ saleId=" + saleId + " ]";
    }
    
}
