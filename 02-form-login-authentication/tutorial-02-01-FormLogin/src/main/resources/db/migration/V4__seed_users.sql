-- 02.07 JPA Users: the people of module 01, now as rows. Same passwords as before, same BCrypt hashes.
-- Passwords: <name>-password, erin: bücher:2026. Only the hashes are stored.
-- The ids are fixed so that the authority rows below can refer to them.

-- alice: a customer
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (1, 'alice', 'alice@bookshop.example', '{bcrypt}$2a$10$vtDKC83ojOJ69XnGyPixOOXS22cMCb6GtHUg5E7cfoH6oZ.pZ7.j.', TRUE, FALSE, TRUE, CURRENT_TIMESTAMP);
-- bob: the administrator
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (2, 'bob', 'bob@bookshop.example', '{bcrypt}$2a$10$NUxcyFOiWfVnwZflaNIoX.wCLFyw7qj1XeONs27F8HbC61VT7FKgG', TRUE, FALSE, TRUE, CURRENT_TIMESTAMP);
-- carol: disabled by an administrator
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (3, 'carol', 'carol@bookshop.example', '{bcrypt}$2a$10$sjizFoOP8z2cfkE.SrM0XeGl5k1Fo3zkajRyjOF9zrS9IdeCeNS.G', FALSE, FALSE, TRUE, CURRENT_TIMESTAMP);
-- dave: the support team
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (4, 'dave', 'dave@bookshop.example', '{bcrypt}$2a$10$Ne81gyIN5aF4nXuwbBqR6OWWbPXFg/5NVyaZ.MMTjeqJUav3/dcQC', TRUE, FALSE, TRUE, CURRENT_TIMESTAMP);
-- erin: a customer; ':' and 'ü' in the password (01.05)
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (5, 'erin', 'erin@bookshop.example', '{bcrypt}$2a$10$7HYsdvHVh039bw1ZUzjwnu2T6A3swECtY3xypAXJuIzNBYD4Pf5Ra', TRUE, FALSE, TRUE, CURRENT_TIMESTAMP);
-- frank: locked (module 12 locks after failed logins)
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (6, 'frank', 'frank@bookshop.example', '{bcrypt}$2a$10$B0AoWrTCpEnTcg37VDh.MufSYhSowB2wvhYa5ru9Wsyid.KsbVcpq', TRUE, TRUE, TRUE, CURRENT_TIMESTAMP);
-- gina: registered, verification link not opened yet (02.11)
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (7, 'gina', 'gina@bookshop.example', '{bcrypt}$2a$10$jfcdfT8D60JsBpGMjfZ.7.MYiNIaH9EYXxSKbkcm2Ljcbxg.hvxRS', TRUE, FALSE, FALSE, CURRENT_TIMESTAMP);

insert into app_user_authority (user_id, authority) values (1, 'ROLE_USER');
insert into app_user_authority (user_id, authority) values (2, 'ROLE_USER');
insert into app_user_authority (user_id, authority) values (2, 'ROLE_ADMIN');
insert into app_user_authority (user_id, authority) values (3, 'ROLE_USER');
insert into app_user_authority (user_id, authority) values (4, 'ROLE_SUPPORT');
insert into app_user_authority (user_id, authority) values (5, 'ROLE_USER');
insert into app_user_authority (user_id, authority) values (6, 'ROLE_USER');
insert into app_user_authority (user_id, authority) values (7, 'ROLE_USER');

-- New registrations get ids after the seed users.
alter table app_user alter column id restart with 100;
