# Architecture stateful et stateless

## Stateful : avec état côté serveur

Dans une architecture **stateful**, le serveur conserve des informations sur la
session de l'utilisateur entre plusieurs requêtes. Après l'authentification,
il crée généralement une session et renvoie au navigateur un identifiant de
session, souvent dans un cookie. Pour les requêtes suivantes, le navigateur
renvoie cet identifiant et le serveur retrouve les données de session
correspondantes.

**Exemple de flux :**

1. L'utilisateur se connecte avec son identifiant et son mot de passe.
2. Le serveur crée une session et renvoie un cookie contenant son identifiant.
3. Le navigateur envoie ce cookie avec ses requêtes suivantes.
4. Le serveur vérifie la session pour retrouver l'utilisateur authentifié.

**Avantages :** révocation et expiration centralisées, contrôle simple des
sessions actives.

**Inconvénients :** stockage et gestion des sessions côté serveur, partage de
cet état nécessaire entre les instances d'une application distribuée.

## Stateless : sans état de session côté serveur

Dans une architecture **stateless**, le serveur ne conserve pas de session
d'authentification entre les requêtes. Chaque requête contient les informations
nécessaires à son traitement, généralement un jeton signé envoyé dans
l'en-tête `Authorization`, par exemple `Authorization: Bearer <jeton>`. Le
serveur vérifie le jeton à chaque requête.

**Avantages :** mise à l'échelle plus simple entre plusieurs instances et
absence de stockage centralisé des sessions.

**Inconvénients :** révocation d'un jeton plus complexe avant son expiration,
et nécessité de protéger soigneusement les jetons côté client.

## Comparaison

| Aspect | Stateful | Stateless |
|---|---|---|
| État d'authentification | Conservé par le serveur | Présent dans chaque requête |
| Mécanisme fréquent | Session identifiée par un cookie | Jeton transmis dans `Authorization` |
| Mise à l'échelle | Nécessite le partage ou l'affinité des sessions | Plus simple entre instances |
| Révocation immédiate | Généralement simple | Peut nécessiter une liste de révocation |
| Usage fréquent | Applications web avec session | API REST avec jetons Bearer |

## Avec Spring Security

La politique de session de Spring Security peut être configurée avec
`SessionCreationPolicy.IF_REQUIRED` pour autoriser la création de sessions
quand elles sont nécessaires, ou `SessionCreationPolicy.STATELESS` pour
indiquer qu'aucune session ne doit être utilisée pour conserver le contexte
d'authentification.

L'ajout de `spring-boot-starter-security` dans le `pom.xml` fournit Spring
Security, mais ne configure pas à lui seul une politique applicative précise.
Spring Boot active néanmoins sa configuration de sécurité par défaut : les
requêtes sont protégées et une authentification par défaut est mise en place.
Il faut donc définir une configuration adaptée à l'application avant de
considérer les endpoints comme librement accessibles ou comme configurés pour
une authentification stateless.

> **À retenir :** stateless ne signifie pas automatiquement « sécurisé » et
> n'empêche pas l'utilisation de cookies. Si un navigateur joint
> automatiquement un cookie d'authentification, le risque CSRF doit toujours
> être évalué. Voir [csrf.md](csrf.md).
