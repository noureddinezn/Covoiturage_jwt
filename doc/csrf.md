# CSRF (Cross-Site Request Forgery)

## Définition

Le **CSRF**, ou **falsification de requête intersites**, est une attaque dans
laquelle un site malveillant pousse le navigateur d'une victime déjà
authentifiée à envoyer une requête à un autre site. Le navigateur peut joindre
automatiquement les cookies de la victime à cette requête. Le serveur reçoit
alors une action qui semble provenir de l'utilisateur, même si celui-ci ne l'a
pas volontairement déclenchée.

Le CSRF ne consiste pas nécessairement à lire la réponse du serveur : l'objectif
est souvent de faire exécuter une action, par exemple modifier des données ou
effectuer une opération au nom de la victime.

## Scénario d'attaque

1. La victime se connecte au site légitime et reçoit un cookie de session.
2. Elle visite ensuite un site malveillant dans le même navigateur.
3. Ce site provoque l'envoi d'une requête vers le site légitime.
4. Le navigateur ajoute automatiquement le cookie de session.
5. Si le serveur ne vérifie pas l'origine de l'action, il peut l'exécuter.

```mermaid
sequenceDiagram
    actor Victime
    participant Navigateur
    participant SiteMalveillant as Site malveillant
    participant Application as Application legitime

    Victime->>Navigateur: Se connecte
    Navigateur->>Application: Identifiants
    Application-->>Navigateur: Cookie de session
    Victime->>Navigateur: Visite le site malveillant
    SiteMalveillant->>Navigateur: Provoque une requete vers l'application
    Navigateur->>Application: Requete + cookie joint automatiquement
    Application-->>Navigateur: Action executee si aucune protection
```

## Protection par jeton CSRF

Une protection courante consiste à utiliser un **jeton CSRF imprévisible**,
associé à la session ou au navigateur :

1. Le serveur fournit le jeton à la page légitime.
2. La page le renvoie dans un champ de formulaire ou un en-tête personnalisé
   lors d'une opération qui modifie l'état (par exemple `POST`, `PUT`, `PATCH`
   ou `DELETE`).
3. Le serveur compare le jeton reçu à celui attendu.
4. Une requête sans jeton valide est rejetée.

Un site tiers peut généralement provoquer l'envoi d'une requête, mais ne peut
pas lire le jeton de la page légitime en raison de la politique de même origine
du navigateur.

## CSRF et Spring Security

Spring Security active la protection CSRF par défaut pour les requêtes qui
modifient l'état. Pour une application web utilisant des sessions et des
formulaires, il est généralement préférable de conserver cette protection et
de transmettre le jeton attendu.

Pour une API qui utilise exclusivement un jeton Bearer dans l'en-tête
`Authorization`, que le navigateur n'ajoute pas automatiquement, le risque
CSRF est généralement réduit. Ce n'est pas le fait d'être une API REST ou
stateless qui suffit à l'éliminer : une authentification par cookie reste
envoyée automatiquement par le navigateur et doit être protégée. Désactiver
CSRF sans vérifier le mécanisme d'authentification peut donc exposer
l'application.

`SameSite` sur les cookies et les contrôles d'origine (`Origin`/`Referer`)
peuvent apporter une défense complémentaire, mais ne remplacent pas à eux seuls
une analyse du mode d'authentification et des jetons CSRF.
