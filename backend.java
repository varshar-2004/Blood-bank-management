import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.io.*;
import java.net.InetSocketAddress;
import java.util.*;
import java.nio.file.*;

public class Backend {

    static class Donor implements Serializable {
        String name;
        String bloodType;
        Donor(String name, String bloodType) {
            this.name = name;
            this.bloodType = bloodType;
        }
    }

    private static List<Donor> donors = new ArrayList<>();
    private static final String DATA_FILE = "donors.dat";

    public static void main(String[] args) throws IOException, ClassNotFoundException {
        loadData();

        HttpServer server = HttpServer.create(new InetSocketAddress(9090), 0);

        // Frontend
        server.createContext("/", exchange -> {
            String html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8">
              <title>Blood Bank Management</title>
              <style>
                body { margin: 0; font-family: Arial, sans-serif; background: #fff0f0; }
                .sidebar { width: 200px; background: #c70000; height: 100vh; color: white; position: fixed; }
                .sidebar h2 { text-align: center; padding: 20px 0; margin: 0; border-bottom: 1px solid #ff4d4d; }
                .sidebar ul { list-style: none; padding: 0; }
                .sidebar ul li { padding: 15px; cursor: pointer; border-bottom: 1px solid #ff4d4d; }
                .sidebar ul li:hover { background: #ff4d4d; }
                .content { margin-left: 200px; padding: 20px; }
                table { border-collapse: collapse; width: 70%; margin-bottom: 20px; background: #fff; }
                th, td { border: 1px solid #c70000; padding: 10px; text-align: center; }
                th { background: #c70000; color: white; }
                input, select, button { padding: 5px; margin: 5px; }
                button { background: #c70000; color: white; border: none; cursor: pointer; }
                button:hover { background: #ff4d4d; }
              </style>
            </head>
            <body>

              <div class="sidebar">
                <h2>Blood Bank</h2>
                <ul>
                  <li onclick="showSection('add')">Add Donor</li>
                  <li onclick="showSection('donors')">Donor List</li>
                  <li onclick="showSection('stock')">Blood Stock</li>
                </ul>
              </div>

              <div class="content">
                <div id="add">
                  <h2>Add Donor</h2>
                  <input type="text" id="donorName" placeholder="Enter Name">
                  <select id="bloodType">
                    <option value="">Select Blood Type</option>
                    <option>A+</option><option>A-</option>
                    <option>B+</option><option>B-</option>
                    <option>O+</option><option>O-</option>
                    <option>AB+</option><option>AB-</option>
                  </select>
                  <button onclick="addDonor()">Add</button>
                </div>

                <div id="donors" style="display:none;">
                  <h2>Donor List</h2>
                  <table id="donorTable">
                    <thead>
                      <tr><th>Name</th><th>Blood Type</th><th>Action</th></tr>
                    </thead>
                    <tbody></tbody>
                  </table>
                </div>

                <div id="stock" style="display:none;">
                  <h2>Blood Stock</h2>
                  <table id="stockTable">
                    <thead><tr><th>Blood Type</th><th>Units</th></tr></thead>
                    <tbody></tbody>
                  </table>
                </div>
              </div>

              <script>
                function showSection(id) {
                  ['add','donors','stock'].forEach(s => document.getElementById(s).style.display='none');
                  document.getElementById(id).style.display='block';
                  if(id==='donors') loadDonors();
                  if(id==='stock') loadStock();
                }

                async function addDonor() {
                  const name = document.getElementById("donorName").value.trim();
                  const blood = document.getElementById("bloodType").value;
                  if(!name || !blood) return alert("Enter name & blood type");
                  await fetch(`/add?name=${encodeURIComponent(name)}&blood=${encodeURIComponent(blood)}`);
                  document.getElementById("donorName").value='';
                  document.getElementById("bloodType").value='';
                  showSection('donors');
                }

                async function deleteDonor(index) {
                  await fetch(`/delete?index=${index}`);
                  loadDonors();
                }

                async function loadDonors() {
                  const res = await fetch("/donors");
                  const text = await res.text();
                  const tbody = document.querySelector("#donorTable tbody");
                  tbody.innerHTML='';
                  if(text){
                    const donors = text.split("|");
                    donors.forEach((d,i)=>{
                      const [name,blood]=d.split(",");
                      const tr=document.createElement("tr");
                      tr.innerHTML=`<td>${name}</td><td>${blood}</td><td><button onclick="deleteDonor(${i})">Delete</button></td>`;
                      tbody.appendChild(tr);
                    });
                  }
                }

                async function loadStock() {
                  const res = await fetch("/stock");
                  const text = await res.text();
                  const tbody = document.querySelector("#stockTable tbody");
                  tbody.innerHTML='';
                  if(text){
                    const items=text.split(",");
                    items.forEach(item=>{
                      const [type,count]=item.split(":");
                      const tr=document.createElement("tr");
                      tr.innerHTML=`<td>${type}</td><td>${count}</td>`;
                      tbody.appendChild(tr);
                    });
                  }
                }

                window.onload = ()=>{ showSection('add'); }
              </script>
            </body>
            </html>
            """;

            exchange.sendResponseHeaders(200, html.getBytes().length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(html.getBytes());
            }
        });

        // Add donor
        server.createContext("/add", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            if (query != null && query.contains("name=") && query.contains("blood=")) {
                String name = query.split("&")[0].substring(5);
                String blood = query.split("&")[1].substring(6);
                donors.add(new Donor(name, blood));
                saveData();
            }
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().close();
        });

        // Delete donor
        server.createContext("/delete", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            if (query != null && query.startsWith("index=")) {
                int idx = Integer.parseInt(query.substring(6));
                if (idx >= 0 && idx < donors.size()) donors.remove(idx);
                saveData();
            }
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().close();
        });

        // Donors list
        server.createContext("/donors", exchange -> {
            StringBuilder sb = new StringBuilder();
            for (Donor d : donors) sb.append(d.name).append(",").append(d.bloodType).append("|");
            exchange.sendResponseHeaders(200, sb.toString().getBytes().length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(sb.toString().getBytes());
            }
        });

        // Blood stock
        server.createContext("/stock", exchange -> {
            Map<String, Integer> stock = new HashMap<>();
            for (Donor d : donors) stock.put(d.bloodType, stock.getOrDefault(d.bloodType,0)+1);
            StringBuilder sb = new StringBuilder();
            for (String type : Arrays.asList("A+","A-","B+","B-","O+","O-","AB+","AB-")) {
                sb.append(type).append(":").append(stock.getOrDefault(type,0)).append(",");
            }
            exchange.sendResponseHeaders(200, sb.toString().getBytes().length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(sb.toString().getBytes());
            }
        });

        System.out.println("Server started at http://localhost:9090");
        server.start();
    }

    private static void saveData() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(DATA_FILE))) {
            oos.writeObject(donors);
        } catch (IOException e) { e.printStackTrace(); }
    }

    @SuppressWarnings("unchecked")
    private static void loadData() {
        if (Files.exists(Path.of(DATA_FILE))) {
            try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(DATA_FILE))) {
                donors = (List<Donor>) ois.readObject();
            } catch (Exception e) { e.printStackTrace(); }
        }
    }
}
