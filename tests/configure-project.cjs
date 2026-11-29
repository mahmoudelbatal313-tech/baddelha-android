// Usage: node tests/configure-project.cjs <development|staging|production> <google-services.json> <database-id>
// Local config only, no Firebase deployment. Run from the project root.
const fs=require('node:fs');const path=require('node:path');const [env,source,database]=process.argv.slice(2);
if(!['development','staging','production'].includes(env)||!source||!database||!/^\(default\)$|^[a-z0-9-]{4,63}$/.test(database)) throw Error('Usage: node tests/configure-project.cjs <environment> <google-services.json> <database-id>');
const config=JSON.parse(fs.readFileSync(source,'utf8'));const id=config.project_info?.project_id;
if(!id||!/^[a-z0-9-]+$/.test(id)||!config.client?.some(c=>c.client_info?.android_client_info?.package_name==='com.aistudio.baddelha.egxmkp'))throw Error('Incorrect Firebase configuration/application ID');
const xmlPath='app/src/main/res/values/firebase_applet_config.xml';let xml=fs.readFileSync(xmlPath,'utf8');
const set=(name,value)=>{const rx=new RegExp(`(<string name="${name}" translatable="false">)[^<]*(</string>)`);if(!rx.test(xml))throw Error('Missing XML field '+name);xml=xml.replace(rx,`$1${value}$2`);};
for(const other of ['development','staging','production'].filter(x=>x!==env))if(xml.includes(`<string name="firebase_${other}_project_id" translatable="false">${id}</string>`))throw Error('A project ID cannot belong to two environments');
set('firebase_'+env+'_project_id',id);set('firestore_database_id',database);
const firebase=JSON.parse(fs.readFileSync('firebase.json','utf8'));firebase.firestore[0].database=database;
fs.writeFileSync(xmlPath,xml);fs.writeFileSync('firebase.json',JSON.stringify(firebase,null,2)+'\n');fs.copyFileSync(source,'app/google-services.json');
const dest=path.join('backend/functions','.env.'+id);let settings=fs.existsSync(dest)?fs.readFileSync(dest,'utf8'):'';settings=settings.replace(/^FIRESTORE_DATABASE_ID=.*\r?\n?/gm,'');fs.writeFileSync(dest,settings.trimEnd()+'\nFIRESTORE_DATABASE_ID='+database+'\n');
console.log('Configured local files for',env,id,database,'; review App Check, auth providers, SHA fingerprints, email secrets, and deployment manually.');
