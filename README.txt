drugzdiamondsmp - Paper 1.21.11 plugin

JAR ELKESZITESE (Java 21 kell)

A) Sajat gepen:
   1. Telepits JDK 21-et es Mavent (https://maven.apache.org)
   2. A projekt mappajaban futtasd:  mvn package
   3. A kesz fajl: target/drugzdiamondsmp.jar  ->  masold a szerver plugins mappajaba

B) GitHubon (nem kell semmit telepiteni):
   1. Csinalj egy uj GitHub repot, es toltsd fel ebbol a mappabol az osszes fajlt
      (a .github mappaval egyutt)
   2. Fent az "Actions" fulon a "Build" lefut, a vegen az "Artifacts" alatt
      letoltheted a drugzdiamondsmp.jar-t

A buzogany allapota a plugins/drugzdiamondsmp/data.yml fajlban van (active-mace-id).
Ha valamiert elakadna (pl. /clear-rel torolted), az "active-mace-id" sort uresre allitva
(leallitott szerveren) ujra lehet craftolni.
