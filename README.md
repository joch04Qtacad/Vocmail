# VocMail

VocMail est une application Android permettant de dicter des messages vocaux, de prendre des photos et d'envoyer le tout par e-mail via Gmail (OAuth2) ou n'importe quel serveur SMTP.

## Fonctionnalités

- **Dictée vocale** : Conversion de la voix en texte en temps réel.
- **Capture photo** : Prise de photos avec résolution réglable.
- **Envoi d'e-mails** : 
  - Intégration Gmail sécurisée via Google Sign-In.
  - Support SMTP personnalisé (ex: Free, Orange, etc.) avec stockage sécurisé des mots de passe.
- **Répertoire** : Gestion d'une liste de destinataires favoris.
- **Notifications** : Notification persistante pour revenir rapidement à la dictée.

## Sécurité

Les informations sensibles comme les mots de passe SMTP sont stockées de manière sécurisée en utilisant `EncryptedSharedPreferences`.

## Licence

Ce projet est sous licence MIT. Voir le fichier [LICENSE](LICENSE) pour plus de détails.
