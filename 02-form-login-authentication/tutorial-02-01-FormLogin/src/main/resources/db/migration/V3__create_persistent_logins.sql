-- 02.06 Remember Me: the table JdbcTokenRepositoryImpl expects (its CREATE_TABLE_SQL, unchanged).
-- One row per remembered browser. series stays the same for a browser; token changes on every use.
create table persistent_logins (
    username  varchar(64) not null,
    series    varchar(64) primary key,
    token     varchar(64) not null,
    last_used timestamp   not null
);
