-- 04.06 Blacklist: access tokens that were revoked before they expired.
-- An access token cannot be "deleted": the client still holds it and its signature is still correct.
-- So the server remembers its id (jti) and refuses it until it expires on its own.
-- expires_at is the token's own exp: after that moment the row is useless and the cleanup job deletes it.
create table access_token_denylist (
    jti        varchar(36) primary key,
    username   varchar(50) not null,
    expires_at timestamp   not null,
    reason     varchar(30) not null,
    denied_at  timestamp   not null
);
create index ix_access_token_denylist_expires on access_token_denylist (expires_at);
