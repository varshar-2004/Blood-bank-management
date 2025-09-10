async function addDonor() {
  const name = document.getElementById("donorName").value.trim();
  if (!name) {
    alert("Please enter a name");
    return;
  }

  try {
    // Use port 9090 to match the backend
    await fetch(`http://localhost:9090/add?name=${encodeURIComponent(name)}`);
    await loadDonors(); // reload donor list after adding
  } catch (error) {
    console.error("Error adding donor:", error);
    alert("Failed to add donor. Make sure the backend is running on port 9090.");
  }
}

async function loadDonors() {
  try {
    const res = await fetch("http://localhost:9090/donors");
    const text = await res.text();
    const donors = text ? text.split(",") : [];

    const donorList = document.getElementById("donorList");
    donorList.innerHTML = "";
    donors.forEach(d => {
      if (d.trim()) { // ignore empty strings
        const li = document.createElement("li");
        li.textContent = d;
        donorList.appendChild(li);
      }
    });
  } catch (error) {
    console.error("Error loading donors:", error);
    alert("Failed to load donors. Make sure the backend is running on port 9090.");
  }
}

window.onload = loadDonors;
