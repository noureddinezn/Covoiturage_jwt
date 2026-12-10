# Refresh Token

## Utilisation

1. `POST /api/auth/login` reçoit `email` et `password`, puis renvoie un Access Token et un Refresh Token.
2. Envoyer l'Access Token dans `Authorization: Bearer <accessToken>` pour accéder aux routes protégées.
3. Quand l'Access Token expire, appeler `POST /api/auth/refresh` avec le Refresh Token. L'ancien Refresh Token est révoqué et un nouveau couple de tokens est renvoyé.
4. `POST /api/auth/logout` révoque le Refresh Token envoyé.

Exemple de requête de renouvellement ou de déconnexion :

```json
{
  "refreshToken": "<refreshToken>"
}
```

Les Refresh Tokens ont une durée de vie de sept jours. La base conserve uniquement leur empreinte SHA-256 dans la table `refresh_tokens`, avec l'utilisateur associé, la date d'expiration et la date de révocation. L'Access Token est un JWT de quinze minutes et n'est pas stocké en base.