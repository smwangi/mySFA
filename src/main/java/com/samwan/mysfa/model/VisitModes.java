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
@Table(name = "VISITMODES")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
@NamedQueries({
    @NamedQuery(name = "VisitModes.findAll", query = "SELECT c FROM VisitModes c where c.isactive = :isactive")
    , @NamedQuery(name = "VisitModes.findByModeId", query = "SELECT c FROM VisitModes c WHERE c.modeId = :modeId")
    , @NamedQuery(name = "VisitModes.findByName", query = "SELECT c FROM VisitModes c WHERE c.name = :name")
    , @NamedQuery(name = "VisitModes.findByDescription", query = "SELECT c FROM VisitModes c WHERE c.description = :description")
    , @NamedQuery(name = "VisitModes.findByIsactive", query = "SELECT c FROM VisitModes c WHERE c.isactive = :isactive")
    , @NamedQuery(name = "VisitModes.findByAddedby", query = "SELECT c FROM VisitModes c WHERE c.addedby = :addedby")
    , @NamedQuery(name = "VisitModes.findByDateadded", query = "SELECT c FROM VisitModes c WHERE c.dateadded = :dateadded")})
public class VisitModes implements Serializable {

    private static final long serialVersionUID = 1L;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "MODE_ID", nullable = false)
    private Long modeId;
    @Size(max = 150)
    @Column(name = "NAME", length = 150)
    private String name;
    @Size(max = 200)
    @Column(name = "DESCRIPTION", length = 200)
    private String description;
    @Column(name = "ISACTIVE")
    private Boolean isactive;
    @Column(name = "ADDEDBY")
    private BigInteger addedby;
    @Column(name = "DATEADDED")
    private Date dateadded;

    public VisitModes() {
    }

    public VisitModes(Long modeId) {
        this.modeId = modeId;
    }

    public Long getModeId() {
        return modeId;
    }

    public void setModeId(Long modeId) {
        this.modeId = modeId;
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

    public Boolean getIsactive() {
        return isactive;
    }

    public void setIsactive(Boolean isactive) {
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

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (modeId != null ? modeId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof VisitModes)) {
            return false;
        }
        VisitModes other = (VisitModes) object;
        if ((this.modeId == null && other.modeId != null) || (this.modeId != null && !this.modeId.equals(other.modeId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.samwan.mysfa.model.VisitModes[ modeId=" + modeId + " ]";
    }
    
}
