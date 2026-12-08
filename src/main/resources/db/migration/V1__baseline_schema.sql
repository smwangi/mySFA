-- Baseline schema for mySFA (PostgreSQL).
--
-- Generated from the JPA entity mappings in com.samwan.mysfa.model, then committed as the
-- starting point. Hibernate runs with ddl-auto=validate, so every later schema change must be
-- made in a new migration (V2__..., V3__...) together with the matching entity change.

create table account_ratings (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    rating_id bigint not null,
    r_name varchar(20),
    primary key (rating_id)
);

create table accounts (
    account_type_id_fk numeric(38,0),
    addedby numeric(38,0),
    assignedto numeric(38,0),
    country_id_fk numeric(38,0),
    county_id_fk numeric(38,0),
    industry_id_fk numeric(38,0),
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    region_id numeric(38,0),
    account_id bigint not null,
    dateadded timestamp(6),
    a_website varchar(100),
    a_email varchar(200),
    a_phone varchar(200),
    a_name varchar(300),
    a_description varchar(355),
    a_address varchar(255),
    a_paddress varchar(255),
    primary key (account_id)
);

create table account_types (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    account_type_id bigint not null,
    a_type varchar(20),
    primary key (account_type_id)
);

create table account_visits (
    account_id_fk numeric(38,0),
    activity_status numeric(38,0),
    addedby numeric(38,0),
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    ispostphoned numeric(38,0),
    visitlead numeric(38,0),
    dateadded timestamp(6),
    enddate timestamp(6),
    startdate timestamp(6),
    visit_id bigint not null,
    v_color varchar(20),
    visitothers varchar(20),
    present text,
    updates text,
    visitdescription varchar(255),
    visitreason varchar(255),
    primary key (visit_id)
);

create table activity_types (
    activity_type numeric(38,0),
    addedby numeric(38,0),
    isactive numeric(38,0),
    dateadded timestamp(6),
    type_id bigint not null,
    name varchar(200),
    description varchar(300),
    primary key (type_id)
);

create table audit_trail (
    trx_id numeric(38,0),
    user_id numeric(38,0),
    id bigint not null,
    log_date timestamp(6),
    type varchar(20),
    host_ip varchar(45),
    description varchar(255),
    primary key (id)
);

create table categories (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    category_id bigint not null,
    category varchar(100),
    cat_description varchar(400),
    primary key (category_id)
);

create table colors (
    c_name varchar(20),
    color_id varchar(20) not null,
    primary key (color_id)
);

create table contacts (
    account_id_fk numeric(38,0),
    addedby numeric(38,0),
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    contact_id bigint not null,
    dateadded timestamp(6),
    c_name varchar(100),
    c_title varchar(200),
    emails varchar(500),
    phonenos varchar(500),
    primary key (contact_id)
);

create table contact_types (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    contact_type_id bigint not null,
    c_type varchar(20),
    primary key (contact_type_id)
);

create table countries (
    isactive numeric(38,0) not null,
    isdeleted numeric(38,0) not null,
    country_id bigint not null,
    c_name varchar(20) not null,
    iso2 varchar(20),
    iso3 varchar(20),
    primary key (country_id)
);

create table departments (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    department_id bigint not null,
    d_name varchar(200) not null,
    primary key (department_id)
);

create table email_logs (
    dateadded timestamp(6),
    log_id bigint not null,
    response_code varchar(20),
    response_text varchar(200),
    subject varchar(400),
    content text,
    recipient text,
    primary key (log_id)
);

create table industries (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    industry_id bigint not null,
    bgcolor varchar(20),
    color varchar(20),
    i_name varchar(200),
    primary key (industry_id)
);

create table opportunities (
    account_id_fk numeric(38,0),
    addedby numeric(38,0),
    country_id numeric(38,0),
    isactive numeric(38,0),
    isconverted numeric(38,0),
    isdeleted numeric(38,0),
    o_assignedto numeric(38,0),
    o_contact numeric(38,0),
    o_leadsource numeric(38,0),
    o_salestage numeric(38,0),
    o_type numeric(38,0),
    product_id numeric(38,0),
    sector_id numeric(38,0),
    visit_id numeric(38,0),
    dateadded timestamp(6),
    o_eclosedate timestamp(6),
    opportunity_id bigint not null,
    o_amount varchar(20),
    o_probability varchar(20),
    o_name varchar(100),
    o_description varchar(4000),
    o_descriptionxxx text,
    o_nextstep varchar(255),
    primary key (opportunity_id)
);

create table opportunity_sources (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    source_id bigint not null,
    s_name varchar(20),
    primary key (source_id)
);

create table opportunity_types (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    type_id bigint not null,
    type varchar(200),
    primary key (type_id)
);

create table products (
    addedby numeric(38,0),
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    p_category numeric(38,0),
    p_manager numeric(38,0),
    p_owner numeric(38,0),
    dateadded timestamp(6),
    p_launch timestamp(6),
    product_id bigint not null,
    p_name varchar(450) not null,
    p_details varchar(2000),
    primary key (product_id)
);

create table regions (
    country_id numeric(38,0),
    isactive numeric(38,0),
    dateadded timestamp(6),
    region_id bigint not null,
    r_name varchar(200),
    primary key (region_id)
);

create table sales (
    account_id numeric(38,0),
    addedby numeric(38,0),
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    product_id numeric(38,0),
    saleby numeric(38,0),
    dateadded timestamp(6),
    s_date timestamp(6),
    sale_id bigint not null,
    s_amount varchar(20),
    s_details text,
    primary key (sale_id)
);

create table salestages (
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    stage_id bigint not null,
    stage varchar(45),
    s_description text,
    primary key (stage_id)
);

create table system_menus (
    isactive numeric(38,0) not null,
    isdeleted numeric(38,0) not null,
    module_id_fk numeric(38,0) not null,
    menu_id bigint not null,
    m_group_access varchar(45) not null,
    m_url varchar(100) not null,
    m_active varchar(255),
    m_name varchar(255) not null,
    primary key (menu_id)
);

create table system_modules (
    country_id_fk numeric(38,0) not null,
    display_id numeric(38,0),
    isactive numeric(38,0) not null,
    isdeleted numeric(38,0) not null,
    module_id bigint not null,
    m_active varchar(20) not null,
    m_directory varchar(20) not null,
    m_icon varchar(20),
    m_group_access varchar(45) not null,
    m_name varchar(45) not null,
    primary key (module_id)
);

create table targets (
    addedby numeric(38,0),
    country_id_fk numeric(38,0),
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    t_amount numeric(38,0),
    dateadded timestamp(6),
    target_id bigint not null,
    t_year varchar(20),
    primary key (target_id)
);

create table usergroups (
    country_id_fk numeric(38,0),
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    group_id bigint not null,
    g_name varchar(20) not null,
    primary key (group_id)
);

create table users (
    activity_alert numeric(38,0),
    addedby numeric(38,0),
    country_id_fk numeric(38,0) not null,
    department_id_fk numeric(38,0),
    group_id_fk numeric(38,0) not null,
    isactive numeric(38,0),
    isdeleted numeric(38,0),
    modifiedby numeric(38,0),
    dateadded timestamp(6),
    datemodified timestamp(6),
    lastlogin timestamp(6),
    user_id bigint not null,
    empnumber varchar(20),
    firstname varchar(20) not null,
    gender varchar(20),
    jobtitle varchar(20),
    lastname varchar(20),
    login varchar(20) not null,
    middlename varchar(20),
    msdin varchar(20),
    emailadd varchar(45) not null,
    pass varchar(100) not null,
    photo varchar(100),
    primary key (user_id)
);

create table visitmodes (
    addedby numeric(38,0),
    isactive boolean,
    dateadded timestamp(6),
    mode_id bigint not null,
    name varchar(150),
    description varchar(200),
    primary key (mode_id)
);
