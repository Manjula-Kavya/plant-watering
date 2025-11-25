const API = "http://localhost:8080";

async function loadPlants() {
    const res = await fetch(API + "/plants");
    const data = await res.json();

    let html = "";
    data.forEach(p => {
        html += `
            <div>
                <b>${p.plant_name}</b> - ${p.plant_type}  
                <br>Next Water: ${p.next_water_date}
                <br><button onclick="waterPlant(${p.plant_id})">Water</button>
                <hr>
            </div>`;
    });

    document.getElementById("plantList").innerHTML = html;
}

async function addPlant() {
    let plant = {
        plant_name: pname.value,
        plant_type: ptype.value,
        watering_frequency: parseInt(freq.value),
        last_watered_date: last.value
    };

    await fetch(API + "/plants", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(plant)
    });

    loadPlants();
}

async function waterPlant(id) {
    await fetch(API + "/water/" + id, { method: "POST" });
    loadPlants();
}

loadPlants();
