/**
 * Import function triggers from their respective submodules:
 *
 * const {onCall} = require("firebase-functions/v2/https");
 * const {onDocumentWritten} = require("firebase-functions/v2/firestore");
 *
 * See a full list of supported triggers at https://firebase.google.com/docs/functions
 */

const {setGlobalOptions} = require("firebase-functions");
const {onRequest} = require("firebase-functions/https");
const logger = require("firebase-functions/logger");

// dodala sam ja
const { onUserDeleted } = require("firebase-functions/v2/auth");
const admin = require("firebase-admin");
const cloudinary = require("cloudinary").v2;

admin.initializeApp();
const { onDocumentDeleted } = require("firebase-functions/v2/firestore");


exports.cleanupWishlistItemOnDelete = onDocumentDeleted(
  "users/{userId}/wishlist/{itemId}",
  async (event) => {

    const deletedData = event.data?.data();

    if (!deletedData) {
      logger.info("No wishlist data found");
      return;
    }

    const publicId = deletedData.cloudinaru_public_id;

    // ako nema cloudinary slike → nema šta da brišemo
    if (!publicId) {
      logger.info("Wishlist item has no Cloudinary image");
      return;
    }

    try {
      const result = await cloudinary.uploader.destroy(publicId);
      logger.info("Cloudinary wishlist image deleted:", result);
    } catch (error) {
      logger.error("Error deleting Cloudinary wishlist image:", error);
    }
  }
);


// For cost control, you can set the maximum number of containers that can be
// running at the same time. This helps mitigate the impact of unexpected
// traffic spikes by instead downgrading performance. This limit is a
// per-function limit. You can override the limit for each function using the
// `maxInstances` option in the function's options, e.g.
// `onRequest({ maxInstances: 5 }, (req, res) => { ... })`.
// NOTE: setGlobalOptions does not apply to functions using the v1 API. V1
// functions should each use functions.runWith({ maxInstances: 10 }) instead.
// In the v1 API, each function can only serve one request per container, so
// this will be the maximum concurrent request count.
setGlobalOptions({ maxInstances: 10 });

// Create and deploy your first functions
// https://firebase.google.com/docs/functions/get-started

// exports.helloWorld = onRequest((request, response) => {
//   logger.info("Hello logs!", {structuredData: true});
//   response.send("Hello from Firebase!");
// });
