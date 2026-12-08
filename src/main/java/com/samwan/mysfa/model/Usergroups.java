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
@Table(name = "USERGROUPS")//, catalog = "", schema = "TANGAZOLETUCRM")
@NamedQueries({
    @NamedQuery(name = "Usergroups.findAll", query = "SELECT c FROM Usergroups c")
    , @NamedQuery(name = "Usergroups.findByGroupId", query = "SELECT c FROM Usergroups c WHERE c.groupId = :groupId")
    , @NamedQuery(name = "Usergroups.findByGName", query = "SELECT c FROM Usergroups c WHERE c.gName = :gName")
    , @NamedQuery(name = "Usergroups.findByIsactive", query = "SELECT c FROM Usergroups c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "Usergroups.findByIsdeleted", query = "SELECT c FROM Usergroups c WHERE c.isdeleted = :isdeleted")
    , @NamedQuery(name = "Usergroups.findByCountryIdFk", query = "SELECT c FROM Usergroups c WHERE c.countryIdFk = :countryIdFk")})
public class Usergroups implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "GROUP_ID", nullable = false)
    private Long groupId;
    @Basic(optional = false)
    @NotNull
    @Size(min = 1, max = 20)
    @Column(name = "G_NAME", nullable = false, length = 20)
    private String gName;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ISDELETED")
    private BigInteger isdeleted;
    @Column(name = "COUNTRY_ID_FK")
    private BigInteger countryIdFk;

    public Usergroups() {
    }

    public Usergroups(Long groupId) {
        this.groupId = groupId;
    }

    public Usergroups(Long groupId, String gName) {
        this.groupId = groupId;
        this.gName = gName;
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getGName() {
        return gName;
    }

    public void setGName(String gName) {
        this.gName = gName;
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

    public BigInteger getCountryIdFk() {
        return countryIdFk;
    }

    public void setCountryIdFk(BigInteger countryIdFk) {
        this.countryIdFk = countryIdFk;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (groupId != null ? groupId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Usergroups)) {
            return false;
        }
        Usergroups other = (Usergroups) object;
        if ((this.groupId == null && other.groupId != null) || (this.groupId != null && !this.groupId.equals(other.groupId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.Usergroups[ groupId=" + groupId + " ]";
    }
    
}
