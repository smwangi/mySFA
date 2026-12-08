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
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 *
 * @author smwangi
 */
@Entity
@Table(name = "ACTIVITY_TYPES")//, catalog = "", schema = "TANGAZOLETUCRM")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
@NamedQueries({
    @NamedQuery(name = "ActivityTypes.findAll", query = "SELECT c FROM ActivityTypes c")
    , @NamedQuery(name = "ActivityTypes.findByTypeId", query = "SELECT c FROM ActivityTypes c WHERE c.typeId = :typeId")
    , @NamedQuery(name = "ActivityTypes.findByName", query = "SELECT c FROM ActivityTypes c WHERE c.name = :name")
    , @NamedQuery(name = "ActivityTypes.findByDescription", query = "SELECT c FROM ActivityTypes c WHERE c.description = :description")
    , @NamedQuery(name = "ActivityTypes.findByIsactive", query = "SELECT c FROM ActivityTypes c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "ActivityTypes.findByAddedby", query = "SELECT c FROM ActivityTypes c WHERE c.addedby = :addedby")
    , @NamedQuery(name = "ActivityTypes.findByDateadded", query = "SELECT c FROM ActivityTypes c WHERE c.dateadded = :dateadded")
    , @NamedQuery(name = "ActivityTypes.findByActivityType", query = "SELECT c FROM ActivityTypes c WHERE c.activityType = :activityType")})
public class ActivityTypes implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "TYPE_ID", nullable = false)
    private Long typeId;
    @Size(max = 200)
    @Column(name = "NAME", length = 200)
    private String name;
    @Size(max = 300)
    @Column(name = "DESCRIPTION", length = 300)
    private String description;
    @Column(name = "ISACTIVE")
    private BigInteger isactive;
    @Column(name = "ADDEDBY")
    private BigInteger addedby;
    @Column(name = "DATEADDED")
    private Date dateadded;
    @Column(name = "ACTIVITY_TYPE")
    private BigInteger activityType;

    public ActivityTypes() {
    }

    public ActivityTypes(Long typeId) {
        this.typeId = typeId;
    }

    public Long getTypeId() {
        return typeId;
    }

    public void setTypeId(Long typeId) {
        this.typeId = typeId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigInteger getIsactive() {
        return isactive;
    }

    public void setIsactive(BigInteger isactive) {
        this.isactive = isactive;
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

    public BigInteger getActivityType() {
        return activityType;
    }

    public void setActivityType(BigInteger activityType) {
        this.activityType = activityType;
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
        if (!(object instanceof ActivityTypes)) {
            return false;
        }
        ActivityTypes other = (ActivityTypes) object;
        if ((this.typeId == null && other.typeId != null) || (this.typeId != null && !this.typeId.equals(other.typeId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.ActivityTypes[ typeId=" + typeId + " ]";
    }
    
}
