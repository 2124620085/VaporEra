const fs = require('fs');
const path = require('path');

// Ordinary buckets use the same fluid mask as TFC's brine and beer buckets.
module.exports = function writeBucket(id) {
  const dir = path.join(__dirname, '../src/main/resources/assets/vaporeora/models/item/bucket');
  fs.mkdirSync(dir, { recursive: true });
  const model = {
    loader: 'neoforge:fluid_container',
    parent: 'neoforge:item/bucket',
    fluid: `vaporeora:${id}`,
  };
  fs.writeFileSync(path.join(dir, `${id}.json`), JSON.stringify(model, null, 2) + '\n');
};
