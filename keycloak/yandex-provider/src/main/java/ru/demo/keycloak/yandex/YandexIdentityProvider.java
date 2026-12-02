package ru.demo.keycloak.yandex;

import com.fasterxml.jackson.databind.JsonNode;

import org.keycloak.broker.oidc.AbstractOAuth2IdentityProvider;
import org.keycloak.broker.oidc.OAuth2IdentityProviderConfig;
import org.keycloak.broker.oidc.mappers.AbstractJsonUserAttributeMapper;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.broker.provider.IdentityBrokerException;
import org.keycloak.broker.provider.util.SimpleHttp;
import org.keycloak.broker.social.SocialIdentityProvider;
import org.keycloak.events.EventBuilder;
import org.keycloak.models.KeycloakSession;

/**
 * Yandex ID is an OAuth 2.0 provider (it does not issue an OIDC id_token),
 * therefore Keycloak's generic OIDC provider cannot be used. This provider
 * follows the same contract as the built-in social providers: exchange the
 * code, call the profile endpoint and build a brokered identity from it.
 */
public class YandexIdentityProvider extends AbstractOAuth2IdentityProvider<OAuth2IdentityProviderConfig>
        implements SocialIdentityProvider<OAuth2IdentityProviderConfig> {

    public static final String DEFAULT_AUTH_URL = "https://oauth.yandex.ru/authorize";
    public static final String DEFAULT_TOKEN_URL = "https://oauth.yandex.ru/token";
    public static final String DEFAULT_USER_INFO_URL = "https://login.yandex.ru/info?format=json";
    public static final String DEFAULT_SCOPE = "login:email login:info";

    public YandexIdentityProvider(KeycloakSession session, OAuth2IdentityProviderConfig config) {
        super(session, config);
        config.setAuthorizationUrl(defaultIfBlank(config.getAuthorizationUrl(), DEFAULT_AUTH_URL));
        config.setTokenUrl(defaultIfBlank(config.getTokenUrl(), DEFAULT_TOKEN_URL));
        config.setUserInfoUrl(defaultIfBlank(config.getUserInfoUrl(), DEFAULT_USER_INFO_URL));
    }

    @Override
    protected String getDefaultScopes() {
        return DEFAULT_SCOPE;
    }

    @Override
    protected BrokeredIdentityContext doGetFederatedIdentity(String accessToken) {
        try (SimpleHttp.Response response = SimpleHttp
                .doGet(getConfig().getUserInfoUrl(), session)
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .asResponse()) {

            if (response.getStatus() < 200 || response.getStatus() >= 300) {
                logger.warnf("Yandex userinfo endpoint returned %d: %s",
                        response.getStatus(), response.asString());
                throw new IdentityBrokerException("Profile could not be retrieved from Yandex");
            }

            return extractIdentityFromProfile(null, response.asJson());
        } catch (IdentityBrokerException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IdentityBrokerException("Profile could not be retrieved from Yandex", exception);
        }
    }

    @Override
    protected BrokeredIdentityContext extractIdentityFromProfile(EventBuilder event, JsonNode profile) {
        String id = getJsonProperty(profile, "id");
        if (id == null) {
            throw new IdentityBrokerException("Yandex profile does not contain id");
        }

        BrokeredIdentityContext user = new BrokeredIdentityContext(id, getConfig());
        user.setId(id);
        user.setBrokerUserId(getConfig().getAlias() + "." + id);
        user.setUsername(firstNonBlank(
                getJsonProperty(profile, "login"),
                getJsonProperty(profile, "default_email"),
                id));
        user.setEmail(getJsonProperty(profile, "default_email"));
        user.setFirstName(getJsonProperty(profile, "first_name"));
        user.setLastName(getJsonProperty(profile, "last_name"));
        user.setName(firstNonBlank(
                getJsonProperty(profile, "real_name"),
                getJsonProperty(profile, "display_name")));
        user.setIdp(this);

        AbstractJsonUserAttributeMapper.storeUserProfileForMapper(user, profile, getConfig().getAlias());
        return user;
    }

    @Override
    protected String getProfileEndpointForValidation(EventBuilder event) {
        return getConfig().getUserInfoUrl();
    }

    private static String defaultIfBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
